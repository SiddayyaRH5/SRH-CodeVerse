package com.srhcodeverse.backend.config;

import com.srhcodeverse.backend.service.CacheInvalidationService;
import com.srhcodeverse.backend.service.HybridCacheService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Single authoritative {@link CacheManager} configuration for SRH CodeVerse.
 *
 * <p>Uses {@link HybridCacheService} as the single source of truth for bounded
 * L1 Caffeine caches (and Redis L2 + Pub/Sub invalidation when enabled). Never
 * registers duplicate {@code CacheManager} beans.
 */
@Configuration
@EnableCaching
@EnableConfigurationProperties(CacheProperties.class)
public class CacheConfig implements CachingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);

    public static final String PUBLIC_LEADERBOARD_CACHE = CacheProperties.PUBLIC_LEADERBOARD;
    public static final String PUBLIC_COURSE_CATALOG_CACHE = CacheProperties.PUBLIC_COURSE_CATALOG;
    public static final String PUBLIC_DAILY_CHALLENGE_CACHE = CacheProperties.PUBLIC_DAILY_CHALLENGE;

    @Bean
    @Primary
    public CacheManager cacheManager(
            HybridCacheService hybridCacheService,
            CacheInvalidationService invalidationService) {
        return new HybridSpringCacheManager(hybridCacheService, invalidationService);
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException exception, Cache cache, Object key) {
                log.warn("Cache GET error on region '{}'; falling back to DB: {}", cache.getName(), exception.getMessage());
            }

            @Override
            public void handleCachePutError(RuntimeException exception, Cache cache, Object key, Object value) {
                log.warn("Cache PUT error on region '{}': {}", cache.getName(), exception.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException exception, Cache cache, Object key) {
                log.warn("Cache EVICT error on region '{}': {}", cache.getName(), exception.getMessage());
            }

            @Override
            public void handleCacheClearError(RuntimeException exception, Cache cache) {
                log.warn("Cache CLEAR error on region '{}': {}", cache.getName(), exception.getMessage());
            }
        };
    }

    /**
     * Bridges Spring's CacheManager SPI onto {@link HybridCacheService}'s bounded L1
     * Caffeine instances and routes evictions through {@link CacheInvalidationService}.
     */
    static final class HybridSpringCacheManager implements CacheManager {

        private final HybridCacheService hybridCacheService;
        private final CacheInvalidationService invalidationService;
        private final Map<String, Cache> wrappers = new ConcurrentHashMap<>();

        HybridSpringCacheManager(
                HybridCacheService hybridCacheService,
                CacheInvalidationService invalidationService) {
            this.hybridCacheService = hybridCacheService;
            this.invalidationService = invalidationService;
            for (String name : hybridCacheService.getCacheNames()) {
                getCache(name);
            }
        }

        @Override
        public Cache getCache(String name) {
            return wrappers.computeIfAbsent(name, cacheName -> {
                CaffeineCache delegate = new CaffeineCache(
                        cacheName,
                        asObjectCache(hybridCacheService.getOrCreateLocalCache(cacheName)),
                        false);
                return new InvalidatingCacheWrapper(delegate, invalidationService);
            });
        }

        @Override
        public Collection<String> getCacheNames() {
            return hybridCacheService.getCacheNames();
        }
    }

    @SuppressWarnings("unchecked")
    private static com.github.benmanes.caffeine.cache.Cache<Object, Object> asObjectCache(
            com.github.benmanes.caffeine.cache.Cache<String, Object> cache) {
        return (com.github.benmanes.caffeine.cache.Cache<Object, Object>) (com.github.benmanes.caffeine.cache.Cache<?, ?>) cache;
    }

    static final class InvalidatingCacheWrapper implements Cache {

        private final CaffeineCache delegate;
        private final CacheInvalidationService invalidationService;

        InvalidatingCacheWrapper(CaffeineCache delegate, CacheInvalidationService invalidationService) {
            this.delegate = delegate;
            this.invalidationService = invalidationService;
        }

        @Override
        public String getName() {
            return delegate.getName();
        }

        @Override
        public Object getNativeCache() {
            return delegate.getNativeCache();
        }

        @Override
        public ValueWrapper get(Object key) {
            return delegate.get(key);
        }

        @Override
        public <T> T get(Object key, Class<T> type) {
            return delegate.get(key, type);
        }

        @Override
        public <T> T get(Object key, java.util.concurrent.Callable<T> valueLoader) {
            return delegate.get(key, valueLoader);
        }

        @Override
        public void put(Object key, Object value) {
            delegate.put(key, value);
        }

        @Override
        public void evict(Object key) {
            invalidationService.evictEntry(delegate.getName(), String.valueOf(key));
        }

        @Override
        public void clear() {
            invalidationService.evictRegion(delegate.getName());
        }
    }
}
