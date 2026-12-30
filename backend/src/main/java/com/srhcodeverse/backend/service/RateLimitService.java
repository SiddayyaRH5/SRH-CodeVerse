package com.srhcodeverse.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Shared-store rate limiter (Redis atomic fixed window when enabled and healthy)
 * with an automatic bounded in-memory fallback for single-instance dev or outages.
 * Never logs raw client identifiers, passwords, or tokens.
 */
@Service
public class RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitService.class);
    private static final int MAX_LOCAL_BUCKETS = 10_000;

    private final StringRedisTemplate redisTemplate;
    private final String keyNamespace;
    private final Clock clock;
    private final Map<String, LocalWindow> localWindows = new ConcurrentHashMap<>();

    public record RateLimitResult(boolean allowed, long retryAfterSeconds) {
    }

    @Autowired
    public RateLimitService(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            @Value("${codeverse.cache.key-namespace:srhcv:v1}") String keyNamespace) {
        this(redisTemplateProvider.getIfAvailable(), keyNamespace, Clock.systemUTC());
    }

    RateLimitService(StringRedisTemplate redisTemplate, String keyNamespace, Clock clock) {
        this.redisTemplate = redisTemplate;
        this.keyNamespace = (keyNamespace == null || keyNamespace.isBlank()) ? "srhcv:v1" : keyNamespace.trim();
        this.clock = clock;
    }

    public RateLimitResult check(String bucket, String rawKey, int maxRequests, Duration window) {
        if (maxRequests <= 0 || window == null || window.isZero() || window.isNegative()) {
            return new RateLimitResult(true, 0);
        }
        String hashedKey = sha256Prefix(rawKey == null ? "unknown" : rawKey);
        long windowSeconds = Math.max(1L, window.toSeconds());

        if (redisTemplate != null) {
            try {
                return checkRedis(bucket, hashedKey, maxRequests, windowSeconds);
            } catch (Exception ex) {
                log.warn("Rate limiter Redis unavailable for bucket '{}'; falling back to local window: {}",
                        bucket, ex.getMessage());
            }
        }
        return checkLocal(bucket + ":" + hashedKey, maxRequests, windowSeconds);
    }

    private RateLimitResult checkRedis(String bucket, String hashedKey, int maxRequests, long windowSeconds) {
        long epochSecond = clock.instant().getEpochSecond();
        long windowSlot = epochSecond / windowSeconds;
        String redisKey = keyNamespace + ":rl:" + bucket + ":" + hashedKey + ":" + windowSlot;

        Long count = redisTemplate.opsForValue().increment(redisKey);
        if (count != null && count == 1L) {
            redisTemplate.expire(redisKey, Duration.ofSeconds(windowSeconds + 1));
        }
        long current = count == null ? 1L : count;
        if (current <= maxRequests) {
            return new RateLimitResult(true, 0);
        }
        long retryAfter = Math.max(1L, windowSeconds - (epochSecond % windowSeconds));
        return new RateLimitResult(false, retryAfter);
    }

    private RateLimitResult checkLocal(String key, int maxRequests, long windowSeconds) {
        long epochSecond = clock.instant().getEpochSecond();
        long windowSlot = epochSecond / windowSeconds;

        if (localWindows.size() > MAX_LOCAL_BUCKETS) {
            localWindows.entrySet().removeIf(entry -> entry.getValue().slot < windowSlot);
            if (localWindows.size() > MAX_LOCAL_BUCKETS) {
                localWindows.clear();
            }
        }

        LocalWindow state = localWindows.compute(key, (k, existing) -> {
            if (existing == null || existing.slot != windowSlot) {
                return new LocalWindow(windowSlot, new AtomicInteger(1));
            }
            existing.count.incrementAndGet();
            return existing;
        });

        if (state.count.get() <= maxRequests) {
            return new RateLimitResult(true, 0);
        }
        long retryAfter = Math.max(1L, windowSeconds - (epochSecond % windowSeconds));
        return new RateLimitResult(false, retryAfter);
    }

    private static String sha256Prefix(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8))).substring(0, 24);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private record LocalWindow(long slot, AtomicInteger count) {
    }
}
