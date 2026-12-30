package com.srhcodeverse.backend.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

/**
 * Records privacy-safe cache metrics for L1 (Caffeine), L2 (Redis), database
 * fallback loads, errors, and invalidations via Micrometer. Never tags metrics
 * with user identifiers, cache keys, or private payloads.
 */
@Component
public class CacheMetricsConfig {

    private final MeterRegistry registry;
    private final Map<String, AtomicLong> localHits = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> localMisses = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> redisHits = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> redisMisses = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> redisErrors = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> dbLoads = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> invalidations = new ConcurrentHashMap<>();
    private final AtomicInteger circuitOpenGauge = new AtomicInteger(0);

    @Autowired
    public CacheMetricsConfig(ObjectProvider<MeterRegistry> registryProvider) {
        this.registry = registryProvider.getIfAvailable();
        if (this.registry != null) {
            Gauge.builder("codeverse.cache.redis.circuit.open", circuitOpenGauge, AtomicInteger::get)
                    .description("1 when Redis circuit breaker is open (degraded fallback mode), 0 when closed")
                    .register(this.registry);
        }
    }

    /** Standalone constructor for unit tests without a Spring container. */
    public CacheMetricsConfig() {
        this.registry = null;
    }

    public void recordLocalHit(String cacheName) {
        localHits.computeIfAbsent(cacheName, k -> new AtomicLong()).incrementAndGet();
        increment("codeverse.cache.l1.hits", "cache", cacheName);
    }

    public void recordLocalMiss(String cacheName) {
        localMisses.computeIfAbsent(cacheName, k -> new AtomicLong()).incrementAndGet();
        increment("codeverse.cache.l1.misses", "cache", cacheName);
    }

    public void recordLocalEviction(String cacheName) {
        increment("codeverse.cache.l1.evictions", "cache", cacheName);
    }

    public void recordRedisHit(String cacheName) {
        redisHits.computeIfAbsent(cacheName, k -> new AtomicLong()).incrementAndGet();
        increment("codeverse.cache.l2.hits", "cache", cacheName);
    }

    public void recordRedisMiss(String cacheName) {
        redisMisses.computeIfAbsent(cacheName, k -> new AtomicLong()).incrementAndGet();
        increment("codeverse.cache.l2.misses", "cache", cacheName);
    }

    public void recordRedisError(String cacheName, String operation) {
        redisErrors.computeIfAbsent(cacheName, k -> new AtomicLong()).incrementAndGet();
        if (registry != null) {
            Counter.builder("codeverse.cache.l2.errors")
                    .tag("cache", cacheName)
                    .tag("operation", operation)
                    .register(registry)
                    .increment();
        }
    }

    public void recordRedisLatency(String cacheName, String operation, long durationNanos) {
        if (registry != null) {
            Timer.builder("codeverse.cache.l2.latency")
                    .tag("cache", cacheName)
                    .tag("operation", operation)
                    .register(registry)
                    .record(durationNanos, TimeUnit.NANOSECONDS);
        }
    }

    public void recordDbLoad(String cacheName, long durationNanos) {
        dbLoads.computeIfAbsent(cacheName, k -> new AtomicLong()).incrementAndGet();
        increment("codeverse.cache.db.loads", "cache", cacheName);
        if (registry != null) {
            Timer.builder("codeverse.cache.db.load.duration")
                    .tag("cache", cacheName)
                    .register(registry)
                    .record(durationNanos, TimeUnit.NANOSECONDS);
        }
    }

    public void recordInvalidation(String cacheName, String source) {
        invalidations.computeIfAbsent(cacheName, k -> new AtomicLong()).incrementAndGet();
        if (registry != null) {
            Counter.builder("codeverse.cache.invalidations")
                    .tag("cache", cacheName)
                    .tag("source", source)
                    .register(registry)
                    .increment();
        }
    }

    public void bindLocalCacheSize(String cacheName, LongSupplier sizeSupplier) {
        if (registry != null) {
            Gauge.builder("codeverse.cache.l1.estimated.size", sizeSupplier, LongSupplier::getAsLong)
                    .tag("cache", cacheName)
                    .description("Estimated entry count in Caffeine L1 cache")
                    .register(registry);
        }
    }

    public void setRedisCircuitOpen(boolean open) {
        circuitOpenGauge.set(open ? 1 : 0);
    }

    public long getLocalHits(String cacheName) {
        return countOf(localHits, cacheName);
    }

    public long getLocalMisses(String cacheName) {
        return countOf(localMisses, cacheName);
    }

    public long getRedisHits(String cacheName) {
        return countOf(redisHits, cacheName);
    }

    public long getRedisMisses(String cacheName) {
        return countOf(redisMisses, cacheName);
    }

    public long getRedisErrors(String cacheName) {
        return countOf(redisErrors, cacheName);
    }

    public long getDbLoads(String cacheName) {
        return countOf(dbLoads, cacheName);
    }

    public long getInvalidations(String cacheName) {
        return countOf(invalidations, cacheName);
    }

    public boolean isRedisCircuitOpen() {
        return circuitOpenGauge.get() == 1;
    }

    private void increment(String meterName, String tagKey, String tagValue) {
        if (registry != null) {
            Counter.builder(meterName)
                    .tag(tagKey, tagValue)
                    .register(registry)
                    .increment();
        }
    }

    private static long countOf(Map<String, AtomicLong> map, String cacheName) {
        AtomicLong counter = map.get(cacheName);
        return counter == null ? 0L : counter.get();
    }
}
