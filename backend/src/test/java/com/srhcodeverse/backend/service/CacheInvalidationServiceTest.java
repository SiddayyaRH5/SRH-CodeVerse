package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.CacheMetricsConfig;
import com.srhcodeverse.backend.config.CacheProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class CacheInvalidationServiceTest {

    private CacheProperties properties;
    private CacheMetricsConfig metrics;
    private StringRedisTemplate redisTemplate;
    private HybridCacheService hybridCache;
    private CacheInvalidationService invalidationService;

    @BeforeEach
    void setUp() {
        properties = new CacheProperties();
        properties.setEnabled(true);
        properties.setKeyNamespace("test:v1");
        properties.getRedis().setEnabled(true);
        properties.getRedis().setInvalidationChannel("test:cache:invalidation");

        metrics = new CacheMetricsConfig();
        redisTemplate = mock(StringRedisTemplate.class);
        hybridCache = new HybridCacheService(
                properties, metrics, redisTemplate, HybridCacheService.createSafeObjectMapper(), Clock.systemUTC()
        );
        invalidationService = new CacheInvalidationService(
                hybridCache, properties, metrics, redisTemplate, "instance-A"
        );
    }

    @Test
    void evictEntryClearsLocalRedisAndPublishesEvent() {
        hybridCache.getOrCreateLocalCache(CacheProperties.PUBLIC_COURSE_DETAIL).put("java", "cached");

        invalidationService.evictEntry(CacheProperties.PUBLIC_COURSE_DETAIL, "java");

        assertNull(hybridCache.getOrCreateLocalCache(CacheProperties.PUBLIC_COURSE_DETAIL).getIfPresent("java"));
        verify(redisTemplate).delete("test:v1:publicCourseDetail:java");
        verify(redisTemplate).convertAndSend(eq("test:cache:invalidation"), contains("\"instanceId\":\"instance-A\""));
    }

    @Test
    void onRemoteInvalidationEvictsPeerCacheButIgnoresSelfAndMalformedPayload() {
        hybridCache.getOrCreateLocalCache(CacheProperties.PUBLIC_PROBLEM_DETAIL).put("7", "problem-7");

        // Self-echoed message is ignored.
        invalidationService.onRemoteInvalidation(
                "{\"instanceId\":\"instance-A\",\"cacheName\":\"publicProblemDetail\",\"key\":\"7\",\"evictAll\":false}"
        );
        assertEquals("problem-7", hybridCache.getOrCreateLocalCache(CacheProperties.PUBLIC_PROBLEM_DETAIL).getIfPresent("7"));

        // Malformed payload is ignored safely.
        assertDoesNotThrow(() -> invalidationService.onRemoteInvalidation("{not-valid-json"));
        assertEquals("problem-7", hybridCache.getOrCreateLocalCache(CacheProperties.PUBLIC_PROBLEM_DETAIL).getIfPresent("7"));

        // Peer message evicts local L1 entry.
        invalidationService.onRemoteInvalidation(
                "{\"instanceId\":\"instance-B\",\"cacheName\":\"publicProblemDetail\",\"key\":\"7\",\"evictAll\":false}"
        );
        assertNull(hybridCache.getOrCreateLocalCache(CacheProperties.PUBLIC_PROBLEM_DETAIL).getIfPresent("7"));
    }

    @Test
    void runAfterCommitDefersActionUntilTransactionCommits() {
        AtomicInteger runs = new AtomicInteger();
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            invalidationService.runAfterCommit(runs::incrementAndGet);
            assertEquals(0, runs.get(), "Invalidation must wait for transaction commit");

            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }
            assertEquals(1, runs.get());
        } finally {
            TransactionSynchronizationManager.setActualTransactionActive(false);
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
