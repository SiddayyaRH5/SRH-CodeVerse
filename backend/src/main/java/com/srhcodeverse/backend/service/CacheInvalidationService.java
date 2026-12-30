package com.srhcodeverse.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.config.CacheMetricsConfig;
import com.srhcodeverse.backend.config.CacheProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Coordinates targeted, post-commit cache invalidation across L1 Caffeine,
 * L2 Redis, and peer backend instances via Redis Pub/Sub.
 */
@Service
public class CacheInvalidationService {

    private static final Logger log = LoggerFactory.getLogger(CacheInvalidationService.class);

    private final HybridCacheService hybridCache;
    private final CacheProperties properties;
    private final CacheMetricsConfig metrics;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final String instanceId;

    public record InvalidationEvent(
            String instanceId,
            String cacheName,
            String key,
            boolean evictAll) {
    }

    @Autowired
    public CacheInvalidationService(
            HybridCacheService hybridCache,
            CacheProperties properties,
            CacheMetricsConfig metrics,
            ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this(hybridCache, properties, metrics, redisTemplateProvider.getIfAvailable(), UUID.randomUUID().toString());
    }

    CacheInvalidationService(
            HybridCacheService hybridCache,
            CacheProperties properties,
            CacheMetricsConfig metrics,
            StringRedisTemplate redisTemplate,
            String instanceId) {
        this.hybridCache = hybridCache;
        this.properties = properties;
        this.metrics = metrics;
        this.redisTemplate = redisTemplate;
        this.objectMapper = hybridCache.objectMapper();
        this.instanceId = instanceId;
    }

    public void invalidateCourseCatalog() {
        runAfterCommit(() -> {
            evictRegion(CacheProperties.PUBLIC_COURSE_CATALOG);
            evictRegion(CacheProperties.PUBLIC_COURSE_CATEGORIES);
            evictRegion(CacheProperties.PUBLIC_SEARCH);
        });
    }

    public void invalidateCourse(String slug) {
        runAfterCommit(() -> {
            if (slug != null && !slug.isBlank()) {
                evictEntry(CacheProperties.PUBLIC_COURSE_DETAIL, slug);
            }
            evictRegion(CacheProperties.PUBLIC_COURSE_CATALOG);
            evictRegion(CacheProperties.PUBLIC_COURSE_CATEGORIES);
            evictRegion(CacheProperties.PUBLIC_SEARCH);
        });
    }

    public void invalidateCourseCategories() {
        runAfterCommit(() -> evictRegion(CacheProperties.PUBLIC_COURSE_CATEGORIES));
    }

    public void invalidateProblemCatalog() {
        runAfterCommit(() -> {
            evictRegion(CacheProperties.PUBLIC_PROBLEM_CATALOG);
            evictRegion(CacheProperties.PUBLIC_PROBLEM_METADATA);
            evictRegion(CacheProperties.PUBLIC_SEARCH);
        });
    }

    public void invalidateProblem(Long problemId) {
        runAfterCommit(() -> {
            if (problemId != null) {
                evictEntry(CacheProperties.PUBLIC_PROBLEM_DETAIL, String.valueOf(problemId));
            }
            evictRegion(CacheProperties.PUBLIC_PROBLEM_CATALOG);
            evictRegion(CacheProperties.PUBLIC_PROBLEM_METADATA);
            evictRegion(CacheProperties.PUBLIC_SEARCH);
            evictRegion(CacheProperties.DASHBOARD_TRAINER);
        });
    }

    public void invalidateLeaderboard() {
        runAfterCommit(() -> evictRegion(CacheProperties.PUBLIC_LEADERBOARD));
    }

    public void invalidateDailyChallenge() {
        runAfterCommit(() -> evictEntry(CacheProperties.PUBLIC_DAILY_CHALLENGE, LocalDate.now().toString()));
    }

    public void invalidateStudentDashboard(Long userId) {
        if (userId == null) {
            return;
        }
        runAfterCommit(() -> evictEntry(CacheProperties.DASHBOARD_STUDENT, studentDashboardKey(userId)));
    }

    public void invalidateTrainerDashboard(Long userId) {
        if (userId == null) {
            return;
        }
        runAfterCommit(() -> evictEntry(CacheProperties.DASHBOARD_TRAINER, trainerDashboardKey(userId)));
    }

    public void invalidateAllTrainerDashboards() {
        runAfterCommit(() -> evictRegion(CacheProperties.DASHBOARD_TRAINER));
    }

    public void invalidateLearningProgress(Long userId, String slug) {
        if (userId == null) {
            return;
        }
        runAfterCommit(() -> {
            if (slug != null && !slug.isBlank()) {
                evictEntry(CacheProperties.LEARNING_PROGRESS, progressKey(userId, slug));
            }
            evictEntry(CacheProperties.DASHBOARD_STUDENT, studentDashboardKey(userId));
            evictRegion(CacheProperties.DASHBOARD_TRAINER);
        });
    }

    public void evictEntry(String cacheName, String key) {
        hybridCache.evictLocal(cacheName, key);
        hybridCache.evictRedis(cacheName, key);
        metrics.recordInvalidation(cacheName, "local");
        publishEvent(new InvalidationEvent(instanceId, cacheName, HybridCacheService.normalizeKey(key), false));
    }

    public void evictRegion(String cacheName) {
        hybridCache.evictAllLocal(cacheName);
        // Remove the well-known default/all key for catalog regions without running KEYS/FLUSHDB.
        hybridCache.evictRedis(cacheName, "all");
        metrics.recordInvalidation(cacheName, "local");
        publishEvent(new InvalidationEvent(instanceId, cacheName, null, true));
    }

    /** Handles Redis Pub/Sub invalidation events published by peer backend instances. */
    public void onRemoteInvalidation(String payload) {
        if (payload == null || payload.isBlank()) {
            return;
        }
        try {
            InvalidationEvent event = objectMapper.readValue(payload, InvalidationEvent.class);
            if (event == null || event.cacheName() == null || instanceId.equals(event.instanceId())) {
                return;
            }
            if (event.evictAll()) {
                hybridCache.evictAllLocal(event.cacheName());
            } else if (event.key() != null) {
                hybridCache.evictLocal(event.cacheName(), event.key());
            }
            metrics.recordInvalidation(event.cacheName(), "remote");
        } catch (Exception ex) {
            log.warn("Ignoring malformed cache invalidation event: {}", ex.getMessage());
            metrics.recordRedisError("invalidation", "pubsub-receive");
        }
    }

    public String getInstanceId() {
        return instanceId;
    }

    public static String studentDashboardKey(Long userId) {
        return "dashboard:student:" + userId;
    }

    public static String trainerDashboardKey(Long userId) {
        return "dashboard:trainer:" + userId;
    }

    public static String progressKey(Long userId, String slug) {
        return "progress:" + userId + ":" + slug;
    }

    /** Executes invalidation strictly after DB commit when inside an active transaction. */
    void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private void publishEvent(InvalidationEvent event) {
        if (!hybridCache.isRedisEnabled() || hybridCache.isRedisCircuitOpen() || redisTemplate == null) {
            return;
        }
        try {
            String payload = objectMapper.writeValueAsString(event);
            redisTemplate.convertAndSend(properties.getRedis().getInvalidationChannel(), payload);
        } catch (Exception ex) {
            log.warn("Failed to publish cache invalidation event for region '{}': {}",
                    event.cacheName(), ex.getMessage());
            metrics.recordRedisError(event.cacheName(), "pubsub-publish");
        }
    }
}
