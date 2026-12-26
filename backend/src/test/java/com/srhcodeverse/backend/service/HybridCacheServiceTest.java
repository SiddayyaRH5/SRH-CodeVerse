package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.CacheMetricsConfig;
import com.srhcodeverse.backend.config.CacheProperties;
import com.srhcodeverse.backend.dto.CourseSummaryResponse;
import com.srhcodeverse.backend.dto.LeaderboardEntry;
import com.srhcodeverse.backend.dto.ProblemDetailResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HybridCacheServiceTest {

    private CacheProperties properties;
    private CacheMetricsConfig metrics;
    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOps;
    private MutableClock clock;
    private HybridCacheService cache;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        properties = new CacheProperties();
        properties.setEnabled(true);
        properties.setKeyNamespace("test:v1");
        properties.getRedis().setEnabled(true);
        properties.getRedis().setFailureCooldown(Duration.ofSeconds(30));

        metrics = new CacheMetricsConfig();
        redisTemplate = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        clock = new MutableClock(Instant.parse("2026-12-25T12:00:00Z"));
        cache = new HybridCacheService(
                properties,
                metrics,
                redisTemplate,
                HybridCacheService.createSafeObjectMapper(),
                clock
        );
    }

    @Test
    void l1HitSkipsRedisAndDatabaseOnSecondRead() {
        AtomicInteger dbCalls = new AtomicInteger();
        when(valueOps.get(anyString())).thenReturn(null);

        CourseSummaryResponse first = cache.getOrLoad(
                CacheProperties.PUBLIC_COURSE_DETAIL,
                "java-mastery",
                CourseSummaryResponse.class,
                () -> {
                    dbCalls.incrementAndGet();
                    return CourseSummaryResponse.builder()
                            .id(1L)
                            .slug("java-mastery")
                            .title("Java Mastery")
                            .price(BigDecimal.ZERO)
                            .build();
                }
        );

        CourseSummaryResponse second = cache.getOrLoad(
                CacheProperties.PUBLIC_COURSE_DETAIL,
                "java-mastery",
                CourseSummaryResponse.class,
                () -> {
                    dbCalls.incrementAndGet();
                    throw new AssertionError("DB should not be called on L1 hit");
                }
        );

        assertEquals("java-mastery", first.getSlug());
        assertEquals("Java Mastery", second.getTitle());
        assertEquals(1, dbCalls.get());
        verify(valueOps, times(1)).get("test:v1:publicCourseDetail:java-mastery");
        verify(valueOps, times(1)).set(eq("test:v1:publicCourseDetail:java-mastery"), anyString(), any(Duration.class));
    }

    @Test
    void l2RedisHitPopulatesL1AndAvoidsDatabase() throws Exception {
        ProblemDetailResponse expected = ProblemDetailResponse.builder()
                .id(42L)
                .title("Two Sum")
                .difficulty("EASY")
                .topic("Arrays")
                .build();
        String json = HybridCacheService.createSafeObjectMapper().writeValueAsString(expected);
        when(valueOps.get("test:v1:publicProblemDetail:42")).thenReturn(json);

        AtomicInteger dbCalls = new AtomicInteger();
        ProblemDetailResponse fromRedis = cache.getOrLoad(
                CacheProperties.PUBLIC_PROBLEM_DETAIL,
                "42",
                ProblemDetailResponse.class,
                () -> {
                    dbCalls.incrementAndGet();
                    return null;
                }
        );
        ProblemDetailResponse fromL1 = cache.getOrLoad(
                CacheProperties.PUBLIC_PROBLEM_DETAIL,
                "42",
                ProblemDetailResponse.class,
                () -> {
                    dbCalls.incrementAndGet();
                    return null;
                }
        );

        assertEquals("Two Sum", fromRedis.getTitle());
        assertEquals("Two Sum", fromL1.getTitle());
        assertEquals(0, dbCalls.get());
        verify(valueOps, times(1)).get("test:v1:publicProblemDetail:42");
    }

    @Test
    void serializedJsonContainsNoPolymorphicClassMetadata() {
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        when(valueOps.get(anyString())).thenReturn(null);

        cache.getOrLoadList(
                CacheProperties.PUBLIC_LEADERBOARD,
                "all",
                LeaderboardEntry.class,
                () -> List.of(LeaderboardEntry.builder()
                        .rank(1)
                        .username("alice")
                        .problemsSolved(50)
                        .forgeStreakCurrent(7)
                        .build())
        );

        verify(valueOps).set(eq("test:v1:publicLeaderboard:all"), jsonCaptor.capture(), any(Duration.class));
        assertFalse(jsonCaptor.getValue().contains("@class"), "Redis JSON must never include @class default typing");
        assertTrue(jsonCaptor.getValue().contains("\"username\":\"alice\""));
    }

    @Test
    void redisFailureOpensCircuitBreakerAndRecoversAfterCooldown() {
        when(valueOps.get(anyString()))
                .thenThrow(new RuntimeException("connection refused"))
                .thenReturn(null);

        String v1 = cache.getOrLoad(CacheProperties.PUBLIC_SEARCH, "k1", String.class, () -> "db-1");
        assertEquals("db-1", v1);
        assertTrue(cache.isRedisCircuitOpen());

        // While circuit is open, Redis should not be invoked.
        String v2 = cache.getOrLoad(CacheProperties.PUBLIC_SEARCH, "k2", String.class, () -> "db-2");
        assertEquals("db-2", v2);
        verify(valueOps, times(1)).get(anyString());

        // Advance past cooldown and confirm Redis is called again and circuit closes.
        clock.advance(Duration.ofSeconds(31));
        assertFalse(cache.isRedisCircuitOpen());

        String v3 = cache.getOrLoad(CacheProperties.PUBLIC_SEARCH, "k3", String.class, () -> "db-3");
        assertEquals("db-3", v3);
        verify(valueOps, times(2)).get(anyString());
        assertFalse(cache.isRedisCircuitOpen());
    }

    @Test
    void corruptRedisPayloadIsEvictedAndFallsBackToDatabase() {
        when(valueOps.get("test:v1:publicProblemDetail:99")).thenReturn("{invalid-json");

        ProblemDetailResponse loaded = cache.getOrLoad(
                CacheProperties.PUBLIC_PROBLEM_DETAIL,
                "99",
                ProblemDetailResponse.class,
                () -> ProblemDetailResponse.builder().id(99L).title("Recovered").build()
        );

        assertEquals("Recovered", loaded.getTitle());
        verify(redisTemplate, times(1)).delete("test:v1:publicProblemDetail:99");
    }

    @Test
    void shortLocalTtlExpiresAndReloads() throws Exception {
        properties.getPolicies().put(
                "shortLived",
                new CacheProperties.CachePolicy(Duration.ofMillis(35), Duration.ofSeconds(5), 10)
        );
        HybridCacheService shortCache = new HybridCacheService(
                properties, metrics, null, HybridCacheService.createSafeObjectMapper(), clock
        );

        AtomicInteger counter = new AtomicInteger();
        String first = shortCache.getOrLoad("shortLived", "item", String.class, () -> "v" + counter.incrementAndGet());
        Thread.sleep(60);
        String second = shortCache.getOrLoad("shortLived", "item", String.class, () -> "v" + counter.incrementAndGet());

        assertEquals("v1", first);
        assertEquals("v2", second);
    }

    @Test
    void userScopedKeysRemainIsolated() {
        when(valueOps.get(anyString())).thenReturn(null);

        String student1 = cache.getOrLoad(
                CacheProperties.DASHBOARD_STUDENT,
                CacheInvalidationService.studentDashboardKey(1L),
                String.class,
                () -> "student-one-data"
        );
        String student2 = cache.getOrLoad(
                CacheProperties.DASHBOARD_STUDENT,
                CacheInvalidationService.studentDashboardKey(2L),
                String.class,
                () -> "student-two-data"
        );

        assertEquals("student-one-data", student1);
        assertEquals("student-two-data", student2);
        assertNotEquals(
                CacheInvalidationService.studentDashboardKey(1L),
                CacheInvalidationService.studentDashboardKey(2L)
        );
    }

    @Test
    void hashSearchKeyProducesDeterministicBoundedKey() {
        String a = HybridCacheService.hashSearchKey("  Java Streams ", 0, 20, "title", "difficulty=EASY");
        String b = HybridCacheService.hashSearchKey("java streams", 0, 20, "TITLE", "DIFFICULTY=easy");
        assertEquals(a, b);
        assertTrue(a.startsWith("q:"));
        assertEquals(34, a.length());
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;

        private MutableClock(Instant initial) {
            this.current = new AtomicReference<>(initial);
        }

        void advance(Duration duration) {
            current.updateAndGet(now -> now.plus(duration));
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }
}
