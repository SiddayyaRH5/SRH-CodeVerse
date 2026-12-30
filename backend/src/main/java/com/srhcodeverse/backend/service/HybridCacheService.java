package com.srhcodeverse.backend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.RemovalCause;
import com.srhcodeverse.backend.config.CacheMetricsConfig;
import com.srhcodeverse.backend.config.CacheProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Two-tier hybrid cache engine: L1 Caffeine (instance-local) + L2 Redis (shared).
 *
 * <p>Security invariants:
 * <ul>
 *   <li>Uses safe typed JSON serialization via Jackson without default typing (no {@code @class}).</li>
 *   <li>Never caches null values by default to prevent sticky cache-miss poisoning.</li>
 *   <li>Opens a short circuit breaker on Redis errors so outages degrade cleanly to L1/DB without stalling APIs.</li>
 *   <li>Namespaces every Redis key and hashes oversized search keys to prevent key explosion.</li>
 * </ul>
 */
@Service
public class HybridCacheService {

    private static final Logger log = LoggerFactory.getLogger(HybridCacheService.class);
    private static final int MAX_KEY_LENGTH = 160;

    private final CacheProperties properties;
    private final CacheMetricsConfig metrics;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final Map<String, Cache<String, Object>> localCaches = new ConcurrentHashMap<>();
    private final AtomicReference<Instant> circuitOpenUntil = new AtomicReference<>(Instant.EPOCH);
    private final AtomicBoolean circuitWasOpen = new AtomicBoolean(false);

    @Autowired
    public HybridCacheService(
            CacheProperties properties,
            CacheMetricsConfig metrics,
            ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this(properties, metrics, redisTemplateProvider.getIfAvailable(), createSafeObjectMapper(), Clock.systemUTC());
    }

    HybridCacheService(
            CacheProperties properties,
            CacheMetricsConfig metrics,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            Clock clock) {
        this.properties = properties;
        this.metrics = metrics;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.clock = clock;
        // Pre-register configured caches so metrics gauges bind cleanly at startup.
        properties.getPolicies().keySet().forEach(this::getOrCreateLocalCache);
    }

    public static ObjectMapper createSafeObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.findAndRegisterModules();
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }

    public <T> T getOrLoad(String cacheName, String key, Class<T> type, Supplier<T> loader) {
        return getOrLoadInternal(cacheName, key, objectMapper.constructType(type), loader);
    }

    public <T> T getOrLoad(String cacheName, String key, TypeReference<T> typeRef, Supplier<T> loader) {
        return getOrLoadInternal(cacheName, key, objectMapper.constructType(typeRef), loader);
    }

    public <T> List<T> getOrLoadList(String cacheName, String key, Class<T> elementType, Supplier<List<T>> loader) {
        JavaType listType = objectMapper.getTypeFactory().constructCollectionType(List.class, elementType);
        return getOrLoadInternal(cacheName, key, listType, loader);
    }

    @SuppressWarnings("unchecked")
    private <T> T getOrLoadInternal(String cacheName, String rawKey, JavaType targetType, Supplier<T> loader) {
        if (!properties.isEnabled()) {
            return loadFromDatabase(cacheName, loader);
        }

        String safeKey = normalizeKey(rawKey);
        Cache<String, Object> local = getOrCreateLocalCache(cacheName);

        // 1. L1 Caffeine lookup
        Object localValue = local.getIfPresent(safeKey);
        if (localValue != null) {
            metrics.recordLocalHit(cacheName);
            return (T) localValue;
        }
        metrics.recordLocalMiss(cacheName);

        // 2. L2 Redis lookup (only when enabled & circuit closed)
        if (isRedisCallable()) {
            String redisKey = buildRedisKey(cacheName, safeKey);
            long start = System.nanoTime();
            try {
                String json = redisTemplate.opsForValue().get(redisKey);
                metrics.recordRedisLatency(cacheName, "get", System.nanoTime() - start);
                recordRedisSuccess();

                if (json != null && !json.isBlank()) {
                    try {
                        T decoded = objectMapper.readValue(json, targetType);
                        if (decoded != null) {
                            local.put(safeKey, decoded);
                            metrics.recordRedisHit(cacheName);
                            return decoded;
                        }
                    } catch (Exception deserializeEx) {
                        log.warn("Evicting unreadable Redis cache entry in region '{}' due to schema mismatch: {}",
                                cacheName, deserializeEx.getMessage());
                        metrics.recordRedisError(cacheName, "deserialize");
                        safeRedisDelete(cacheName, redisKey);
                    }
                } else {
                    metrics.recordRedisMiss(cacheName);
                }
            } catch (Exception ex) {
                metrics.recordRedisLatency(cacheName, "get", System.nanoTime() - start);
                handleRedisFailure(cacheName, "get", ex);
            }
        }

        // 3. Database fallback
        T loaded = loadFromDatabase(cacheName, loader);
        if (loaded == null) {
            return null;
        }

        // 4. Populate L2 Redis (best-effort)
        putRedis(cacheName, safeKey, loaded);

        // 5. Populate L1 Caffeine
        local.put(safeKey, loaded);
        return loaded;
    }

    public void putRedis(String cacheName, String rawKey, Object value) {
        if (value == null || !isRedisCallable()) {
            return;
        }
        String safeKey = normalizeKey(rawKey);
        String redisKey = buildRedisKey(cacheName, safeKey);
        Duration ttl = properties.policyFor(cacheName).getRedisTtl();
        long start = System.nanoTime();
        try {
            String json = objectMapper.writeValueAsString(value);
            redisTemplate.opsForValue().set(redisKey, json, ttl);
            metrics.recordRedisLatency(cacheName, "set", System.nanoTime() - start);
            recordRedisSuccess();
        } catch (Exception ex) {
            metrics.recordRedisLatency(cacheName, "set", System.nanoTime() - start);
            handleRedisFailure(cacheName, "set", ex);
        }
    }

    /** Returns the Caffeine L1 cache backing the given region (used by HybridCacheManager). */
    public Cache<String, Object> getOrCreateLocalCache(String cacheName) {
        return localCaches.computeIfAbsent(cacheName, name -> {
            CacheProperties.CachePolicy policy = properties.policyFor(name);
            Cache<String, Object> cache = Caffeine.newBuilder()
                    .maximumSize(Math.max(1, policy.getMaxSize()))
                    .expireAfterWrite(policy.getLocalTtl())
                    .recordStats()
                    .removalListener((key, value, cause) -> {
                        if (cause == RemovalCause.SIZE || cause == RemovalCause.EXPIRED) {
                            metrics.recordLocalEviction(name);
                        }
                    })
                    .build();
            metrics.bindLocalCacheSize(name, cache::estimatedSize);
            return cache;
        });
    }

    public Collection<String> getCacheNames() {
        return Collections.unmodifiableSet(localCaches.keySet());
    }

    public void evictLocal(String cacheName, String rawKey) {
        Cache<String, Object> local = localCaches.get(cacheName);
        if (local != null) {
            local.invalidate(normalizeKey(rawKey));
        }
    }

    public void evictAllLocal(String cacheName) {
        Cache<String, Object> local = localCaches.get(cacheName);
        if (local != null) {
            local.invalidateAll();
        }
    }

    public void evictRedis(String cacheName, String rawKey) {
        if (!isRedisCallable()) {
            return;
        }
        String redisKey = buildRedisKey(cacheName, normalizeKey(rawKey));
        safeRedisDelete(cacheName, redisKey);
    }

    public boolean isRedisEnabled() {
        return properties.getRedis().isEnabled() && redisTemplate != null;
    }

    public boolean isRedisCircuitOpen() {
        return clock.instant().isBefore(circuitOpenUntil.get());
    }

    public String buildRedisKey(String cacheName, String normalizedKey) {
        String ns = properties.getKeyNamespace() == null || properties.getKeyNamespace().isBlank()
                ? "srhcv:v1"
                : properties.getKeyNamespace().trim();
        return ns + ":" + cacheName + ":" + normalizedKey;
    }

    public static String normalizeKey(String rawKey) {
        String value = rawKey == null || rawKey.isBlank() ? "default" : rawKey.trim();
        if (value.length() > MAX_KEY_LENGTH || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            return "h:" + sha256Hex(value);
        }
        return value;
    }

    /** Produces a compact, deterministic, bounded cache key for public search parameters. */
    public static String hashSearchKey(String query, int page, int size, String sort, String filters) {
        String normalized = String.join("|",
                query == null ? "" : query.trim().toLowerCase(),
                String.valueOf(page),
                String.valueOf(size),
                sort == null ? "" : sort.trim().toLowerCase(),
                filters == null ? "" : filters.trim().toLowerCase());
        return "q:" + sha256Hex(normalized).substring(0, 32);
    }

    public ObjectMapper objectMapper() {
        return objectMapper;
    }

    private <T> T loadFromDatabase(String cacheName, Supplier<T> loader) {
        long start = System.nanoTime();
        try {
            return loader.get();
        } finally {
            metrics.recordDbLoad(cacheName, System.nanoTime() - start);
        }
    }

    private boolean isRedisCallable() {
        return isRedisEnabled() && !isRedisCircuitOpen();
    }

    private void safeRedisDelete(String cacheName, String redisKey) {
        long start = System.nanoTime();
        try {
            redisTemplate.delete(redisKey);
            metrics.recordRedisLatency(cacheName, "del", System.nanoTime() - start);
            recordRedisSuccess();
        } catch (Exception ex) {
            metrics.recordRedisLatency(cacheName, "del", System.nanoTime() - start);
            handleRedisFailure(cacheName, "del", ex);
        }
    }

    private void recordRedisSuccess() {
        if (circuitWasOpen.compareAndSet(true, false)) {
            circuitOpenUntil.set(Instant.EPOCH);
            metrics.setRedisCircuitOpen(false);
            log.info("Redis cache connection recovered; circuit breaker closed.");
        }
    }

    private void handleRedisFailure(String cacheName, String operation, Exception ex) {
        metrics.recordRedisError(cacheName, operation);
        Duration cooldown = properties.getRedis().getFailureCooldown();
        circuitOpenUntil.set(clock.instant().plus(cooldown));
        metrics.setRedisCircuitOpen(true);
        if (circuitWasOpen.compareAndSet(false, true)) {
            log.warn("Redis cache unavailable during '{}' on region '{}'; opening circuit for {}s and falling back to L1/DB. Cause: {}",
                    operation, cacheName, cooldown.toSeconds(), ex.getMessage());
        } else {
            log.debug("Redis cache still unavailable during '{}' on region '{}'", operation, cacheName);
        }
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
