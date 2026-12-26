package com.srhcodeverse.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class RateLimitServiceTest {

    @Test
    void localFallbackAllowsUpToLimitThenBlocksUntilNextWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-25T12:00:00Z"));
        RateLimitService service = new RateLimitService(null, "test:v1", clock);

        assertTrue(service.check("auth-login", "10.0.0.1", 2, Duration.ofMinutes(1)).allowed());
        assertTrue(service.check("auth-login", "10.0.0.1", 2, Duration.ofMinutes(1)).allowed());

        RateLimitService.RateLimitResult blocked = service.check("auth-login", "10.0.0.1", 2, Duration.ofMinutes(1));
        assertFalse(blocked.allowed());
        assertTrue(blocked.retryAfterSeconds() >= 1);

        // Different IP has its own isolated window.
        assertTrue(service.check("auth-login", "10.0.0.2", 2, Duration.ofMinutes(1)).allowed());

        // Next minute window resets cleanly.
        clock.advance(Duration.ofSeconds(61));
        assertTrue(service.check("auth-login", "10.0.0.1", 2, Duration.ofMinutes(1)).allowed());
    }

    @SuppressWarnings("unchecked")
    @Test
    void fallsBackSafelyToLocalWindowWhenRedisThrows() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(anyString())).thenThrow(new RuntimeException("redis down"));

        RateLimitService service = new RateLimitService(redis, "test:v1", Clock.systemUTC());
        assertTrue(service.check("auth-otp", "10.0.0.9", 1, Duration.ofMinutes(1)).allowed());
        assertFalse(service.check("auth-otp", "10.0.0.9", 1, Duration.ofMinutes(1)).allowed());
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> now;

        private MutableClock(Instant initial) {
            this.now = new AtomicReference<>(initial);
        }

        void advance(Duration d) {
            now.updateAndGet(cur -> cur.plus(d));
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
            return now.get();
        }
    }
}
