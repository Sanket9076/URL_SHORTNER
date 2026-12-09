package com.urlshortener.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Test
    @SuppressWarnings("unchecked")
    void executesAtomicLuaScriptAndReturnsRetryAfterWhenLimited() {
        RateLimitService service = new RateLimitService(redisTemplate);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any(), any(), any()))
                .thenReturn(List.of(1L, 0L))
                .thenReturn(List.of(0L, 42L));

        RateLimitService.RateLimitDecision first = service.tryConsume("create:ip:1.2.3.4", 2L, 60L);
        assertThat(first.allowed()).isTrue();

        RateLimitService.RateLimitDecision over = service.tryConsume("create:ip:1.2.3.4", 2L, 60L);
        assertThat(over.allowed()).isFalse();
        assertThat(over.retryAfterSeconds()).isEqualTo(42L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void localFallbackEnforcesLimitAndResetsAfterWindow() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-09T12:00:00Z"));
        Clock mutableClock = new Clock() {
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
        };

        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any(), any(), any()))
                .thenThrow(new QueryTimeoutException("Redis down"));

        RateLimitService service = new RateLimitService(redisTemplate, mutableClock);

        assertThat(service.tryConsume("auth:ip:5.6.7.8", 1L, 60L).allowed()).isTrue();
        RateLimitService.RateLimitDecision blocked = service.tryConsume("auth:ip:5.6.7.8", 1L, 60L);
        assertThat(blocked.allowed()).isFalse();
        assertThat(blocked.retryAfterSeconds()).isEqualTo(60L);

        // Advance past the 60s window and verify the limit resets
        now.set(now.get().plusSeconds(61));
        assertThat(service.tryConsume("auth:ip:5.6.7.8", 1L, 60L).allowed()).isTrue();
    }
}
