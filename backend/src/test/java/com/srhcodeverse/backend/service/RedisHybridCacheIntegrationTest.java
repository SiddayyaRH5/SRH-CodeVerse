package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.CacheMetricsConfig;
import com.srhcodeverse.backend.config.CacheProperties;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test against a real disposable Redis 7 container.
 * Automatically skipped when Docker is not available.
 */
@Testcontainers(disabledWithoutDocker = true)
class RedisHybridCacheIntegrationTest {

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @Test
    void sharesEntriesAcrossTwoInstancesAndPropagatesInvalidation() {
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration(
                redis.getHost(), redis.getMappedPort(6379));
        LettuceConnectionFactory connectionFactory = new LettuceConnectionFactory(config);
        connectionFactory.afterPropertiesSet();

        try {
            StringRedisTemplate template = new StringRedisTemplate(connectionFactory);
            template.afterPropertiesSet();

            CacheProperties props = new CacheProperties();
            props.setEnabled(true);
            props.setKeyNamespace("it:v1");
            props.getRedis().setEnabled(true);
            props.getPolicies().put(
                    CacheProperties.PUBLIC_COURSE_DETAIL,
                    new CacheProperties.CachePolicy(Duration.ofMinutes(2), Duration.ofSeconds(30), 50)
            );

            CacheMetricsConfig metrics = new CacheMetricsConfig();
            HybridCacheService nodeA = new HybridCacheService(
                    props, metrics, template, HybridCacheService.createSafeObjectMapper(), Clock.systemUTC());
            HybridCacheService nodeB = new HybridCacheService(
                    props, metrics, template, HybridCacheService.createSafeObjectMapper(), Clock.systemUTC());

            AtomicInteger dbLoads = new AtomicInteger();
            String first = nodeA.getOrLoad(
                    CacheProperties.PUBLIC_COURSE_DETAIL, "java", String.class,
                    () -> {
                        dbLoads.incrementAndGet();
                        return "course-java-v1";
                    });
            // Node B has cold L1 but must hit Node A's Redis L2 entry without calling DB.
            String second = nodeB.getOrLoad(
                    CacheProperties.PUBLIC_COURSE_DETAIL, "java", String.class,
                    () -> {
                        dbLoads.incrementAndGet();
                        return "course-java-v2";
                    });

            assertEquals("course-java-v1", first);
            assertEquals("course-java-v1", second);
            assertEquals(1, dbLoads.get());

            CacheInvalidationService invA = new CacheInvalidationService(nodeA, props, metrics, template, "A");
            CacheInvalidationService invB = new CacheInvalidationService(nodeB, props, metrics, template, "B");

            String payload = "{\"instanceId\":\"A\",\"cacheName\":\"publicCourseDetail\",\"key\":\"java\",\"evictAll\":false}";
            invA.evictEntry(CacheProperties.PUBLIC_COURSE_DETAIL, "java");
            invB.onRemoteInvalidation(payload);

            assertNull(nodeA.getOrCreateLocalCache(CacheProperties.PUBLIC_COURSE_DETAIL).getIfPresent("java"));
            assertNull(nodeB.getOrCreateLocalCache(CacheProperties.PUBLIC_COURSE_DETAIL).getIfPresent("java"));
            assertNull(template.opsForValue().get("it:v1:publicCourseDetail:java"));
        } finally {
            connectionFactory.destroy();
        }
    }
}
