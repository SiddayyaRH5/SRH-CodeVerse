package com.srhcodeverse.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Strongly typed configuration for the Caffeine (L1) + Redis (L2) hybrid cache.
 * No secrets are stored here; Redis credentials come strictly from environment variables.
 */
@Data
@ConfigurationProperties(prefix = "codeverse.cache")
public class CacheProperties {

    public static final String PUBLIC_COURSE_CATALOG = "publicCourseCatalog";
    public static final String PUBLIC_COURSE_DETAIL = "publicCourseDetail";
    public static final String PUBLIC_COURSE_CATEGORIES = "publicCourseCategories";
    public static final String PUBLIC_PROBLEM_CATALOG = "publicProblemCatalog";
    public static final String PUBLIC_PROBLEM_DETAIL = "publicProblemDetail";
    public static final String PUBLIC_PROBLEM_METADATA = "publicProblemMetadata";
    public static final String PUBLIC_LEADERBOARD = "publicLeaderboard";
    public static final String PUBLIC_DAILY_CHALLENGE = "publicDailyChallenge";
    public static final String PUBLIC_SEARCH = "publicSearch";
    public static final String DASHBOARD_STUDENT = "dashboardStudent";
    public static final String DASHBOARD_TRAINER = "dashboardTrainer";
    public static final String LEARNING_PROGRESS = "learningProgress";

    private boolean enabled = true;
    private String keyNamespace = "srhcv:v1";
    private CachePolicy defaultPolicy = new CachePolicy(Duration.ofMinutes(2), Duration.ofMinutes(5), 500);
    private RedisSettings redis = new RedisSettings();
    private Map<String, CachePolicy> policies = defaultPolicies();

    public CachePolicy policyFor(String cacheName) {
        return policies.getOrDefault(cacheName, defaultPolicy);
    }

    public static Map<String, CachePolicy> defaultPolicies() {
        Map<String, CachePolicy> map = new LinkedHashMap<>();
        // Courses (public metadata only; never gated lesson content or entitlements)
        map.put(PUBLIC_COURSE_CATALOG, new CachePolicy(Duration.ofMinutes(2), Duration.ofMinutes(4), 16));
        map.put(PUBLIC_COURSE_DETAIL, new CachePolicy(Duration.ofMinutes(2), Duration.ofMinutes(8), 200));
        map.put(PUBLIC_COURSE_CATEGORIES, new CachePolicy(Duration.ofMinutes(15), Duration.ofMinutes(45), 16));

        // Coding problems (public views only; never hidden test cases or solutions)
        map.put(PUBLIC_PROBLEM_CATALOG, new CachePolicy(Duration.ofMinutes(2), Duration.ofMinutes(3), 16));
        map.put(PUBLIC_PROBLEM_DETAIL, new CachePolicy(Duration.ofMinutes(2), Duration.ofMinutes(8), 500));
        map.put(PUBLIC_PROBLEM_METADATA, new CachePolicy(Duration.ofMinutes(15), Duration.ofMinutes(45), 32));

        // Shared public widgets & bounded search results
        map.put(PUBLIC_LEADERBOARD, new CachePolicy(Duration.ofSeconds(30), Duration.ofSeconds(60), 4));
        map.put(PUBLIC_DAILY_CHALLENGE, new CachePolicy(Duration.ofSeconds(30), Duration.ofSeconds(60), 8));
        map.put(PUBLIC_SEARCH, new CachePolicy(Duration.ofSeconds(30), Duration.ofSeconds(60), 200));

        // User-scoped summaries (always keyed with userId; strictly isolated)
        map.put(DASHBOARD_STUDENT, new CachePolicy(Duration.ofSeconds(30), Duration.ofSeconds(90), 1000));
        map.put(DASHBOARD_TRAINER, new CachePolicy(Duration.ofSeconds(30), Duration.ofSeconds(90), 200));
        map.put(LEARNING_PROGRESS, new CachePolicy(Duration.ofSeconds(30), Duration.ofSeconds(60), 1000));
        return map;
    }

    @Data
    public static class CachePolicy {
        private Duration localTtl = Duration.ofMinutes(2);
        private Duration redisTtl = Duration.ofMinutes(5);
        private long maxSize = 500;

        public CachePolicy() {
        }

        public CachePolicy(Duration localTtl, Duration redisTtl, long maxSize) {
            this.localTtl = localTtl;
            this.redisTtl = redisTtl;
            this.maxSize = maxSize;
        }
    }

    @Data
    public static class RedisSettings {
        private boolean enabled = false;
        private String host = "";
        private int port = 6379;
        private String username = "";
        private String password = "";
        private int database = 0;
        private boolean sslEnabled = false;
        private Duration connectTimeout = Duration.ofSeconds(2);
        private Duration commandTimeout = Duration.ofSeconds(1);
        private Duration failureCooldown = Duration.ofSeconds(30);
        private String invalidationChannel = "srhcv:cache:invalidation";
        private PoolSettings pool = new PoolSettings();
    }

    @Data
    public static class PoolSettings {
        private boolean enabled = true;
        private int maxActive = 16;
        private int maxIdle = 8;
        private int minIdle = 2;
        private Duration maxWait = Duration.ofMillis(500);
    }
}
