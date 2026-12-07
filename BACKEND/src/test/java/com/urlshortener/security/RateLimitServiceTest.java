package com.urlshortener.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        rateLimitService = new RateLimitService(redisTemplate);
    }

    @Test
    void allowsWithinCapacityAndRejectsOverCapacityWithRetryAfter() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("ratelimit:create:ip:1.2.3.4")).thenReturn(1L, 3L);
        when(redisTemplate.getExpire("ratelimit:create:ip:1.2.3.4")).thenReturn(42L);

        RateLimitService.RateLimitDecision first = rateLimitService.tryConsume("create:ip:1.2.3.4", 2L, 60L);
        assertThat(first.allowed()).isTrue();
        verify(redisTemplate).expire("ratelimit:create:ip:1.2.3.4", Duration.ofSeconds(60L));

        RateLimitService.RateLimitDecision over = rateLimitService.tryConsume("create:ip:1.2.3.4", 2L, 60L);
        assertThat(over.allowed()).isFalse();
        assertThat(over.retryAfterSeconds()).isEqualTo(42L);
    }

    @Test
    void fallsBackToLocalBucketWhenRedisUnavailable() {
        when(redisTemplate.opsForValue()).thenThrow(new QueryTimeoutException("Redis down"));

        assertThat(rateLimitService.tryConsume("auth:ip:5.6.7.8", 1L, 60L).allowed()).isTrue();
        RateLimitService.RateLimitDecision second = rateLimitService.tryConsume("auth:ip:5.6.7.8", 1L, 60L);
        assertThat(second.allowed()).isFalse();
        assertThat(second.retryAfterSeconds()).isGreaterThanOrEqualTo(1L);
    }
}
