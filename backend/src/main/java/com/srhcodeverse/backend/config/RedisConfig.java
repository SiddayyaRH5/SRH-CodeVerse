package com.srhcodeverse.backend.config;

import com.srhcodeverse.backend.service.CacheInvalidationService;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.SocketOptions;
import io.lettuce.core.TimeoutOptions;
import io.lettuce.core.api.StatefulConnection;
import io.lettuce.core.resource.ClientResources;
import io.lettuce.core.resource.DefaultClientResources;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisPassword;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettucePoolingClientConfiguration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.nio.charset.StandardCharsets;

/**
 * Optional Redis (L2) + Pub/Sub invalidation configuration.
 *
 * <p>Activated only when {@code codeverse.cache.redis.enabled=true} and a non-blank
 * {@code REDIS_HOST} is supplied. Intentionally declares NO {@code CacheManager} bean so
 * {@link CacheConfig} remains the single authoritative cache manager.
 */
@Configuration
@ConditionalOnExpression("${codeverse.cache.redis.enabled:false} && !'${codeverse.cache.redis.host:}'.trim().isEmpty()")
public class RedisConfig {

    private static final Logger log = LoggerFactory.getLogger(RedisConfig.class);

    @Bean(destroyMethod = "shutdown")
    public ClientResources redisClientResources() {
        return DefaultClientResources.create();
    }

    @Bean
    public LettuceConnectionFactory redisConnectionFactory(
            CacheProperties cacheProperties,
            ClientResources redisClientResources) {
        CacheProperties.RedisSettings redis = cacheProperties.getRedis();

        RedisStandaloneConfiguration serverConfig = new RedisStandaloneConfiguration(redis.getHost().trim(), redis.getPort());
        serverConfig.setDatabase(redis.getDatabase());
        if (redis.getUsername() != null && !redis.getUsername().isBlank()) {
            serverConfig.setUsername(redis.getUsername().trim());
        }
        if (redis.getPassword() != null && !redis.getPassword().isBlank()) {
            serverConfig.setPassword(RedisPassword.of(redis.getPassword()));
        }

        ClientOptions clientOptions = ClientOptions.builder()
                .socketOptions(SocketOptions.builder()
                        .connectTimeout(redis.getConnectTimeout())
                        .build())
                .timeoutOptions(TimeoutOptions.enabled(redis.getCommandTimeout()))
                .autoReconnect(true)
                .build();

        LettuceClientConfiguration clientConfig;
        if (redis.getPool().isEnabled()) {
            GenericObjectPoolConfig<StatefulConnection<?, ?>> poolConfig = new GenericObjectPoolConfig<>();
            poolConfig.setMaxTotal(redis.getPool().getMaxActive());
            poolConfig.setMaxIdle(redis.getPool().getMaxIdle());
            poolConfig.setMinIdle(redis.getPool().getMinIdle());
            poolConfig.setMaxWait(redis.getPool().getMaxWait());
            poolConfig.setTestOnBorrow(false);
            poolConfig.setTestWhileIdle(true);

            LettucePoolingClientConfiguration.LettucePoolingClientConfigurationBuilder builder =
                    LettucePoolingClientConfiguration.builder()
                            .clientResources(redisClientResources)
                            .clientOptions(clientOptions)
                            .commandTimeout(redis.getCommandTimeout())
                            .poolConfig(poolConfig);
            if (redis.isSslEnabled()) {
                builder.useSsl();
            }
            clientConfig = builder.build();
        } else {
            LettuceClientConfiguration.LettuceClientConfigurationBuilder builder =
                    LettuceClientConfiguration.builder()
                            .clientResources(redisClientResources)
                            .clientOptions(clientOptions)
                            .commandTimeout(redis.getCommandTimeout());
            if (redis.isSslEnabled()) {
                builder.useSsl();
            }
            clientConfig = builder.build();
        }

        log.info("Configured Redis L2 cache connection factory for host={} port={} db={} ssl={}",
                redis.getHost().trim(), redis.getPort(), redis.getDatabase(), redis.isSslEnabled());
        return new LettuceConnectionFactory(serverConfig, clientConfig);
    }

    @Bean
    public StringRedisTemplate stringRedisTemplate(LettuceConnectionFactory redisConnectionFactory) {
        return new StringRedisTemplate(redisConnectionFactory);
    }

    @Bean
    public RedisMessageListenerContainer cacheInvalidationListenerContainer(
            LettuceConnectionFactory redisConnectionFactory,
            CacheProperties cacheProperties,
            CacheInvalidationService invalidationService) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(redisConnectionFactory);
        container.addMessageListener(
                (message, pattern) -> invalidationService.onRemoteInvalidation(
                        new String(message.getBody(), StandardCharsets.UTF_8)),
                new ChannelTopic(cacheProperties.getRedis().getInvalidationChannel()));
        container.setErrorHandler(error ->
                log.warn("Redis cache invalidation listener error (will auto-recover): {}", error.getMessage()));
        return container;
    }

    /** Spring Boot 4 HealthIndicator reporting Redis L2 status without exposing credentials. */
    @Bean("redisCacheHealthIndicator")
    public HealthIndicator redisCacheHealthIndicator(
            LettuceConnectionFactory connectionFactory,
            CacheMetricsConfig metrics) {
        return () -> {
            long start = System.nanoTime();
            try (RedisConnection conn = connectionFactory.getConnection()) {
                String pong = conn.ping();
                long latencyMs = (System.nanoTime() - start) / 1_000_000L;
                if ("PONG".equalsIgnoreCase(pong)) {
                    return Health.up()
                            .withDetail("mode", "hybrid-caffeine-redis")
                            .withDetail("pingMs", latencyMs)
                            .withDetail("circuitOpen", metrics.isRedisCircuitOpen())
                            .build();
                }
                return Health.down()
                        .withDetail("mode", "degraded-caffeine-db")
                        .withDetail("ping", pong == null ? "null" : pong)
                        .build();
            } catch (Exception ex) {
                return Health.down()
                        .withDetail("mode", "degraded-caffeine-db")
                        .withDetail("circuitOpen", metrics.isRedisCircuitOpen())
                        .withDetail("error", ex.getClass().getSimpleName())
                        .build();
            }
        };
    }
}
