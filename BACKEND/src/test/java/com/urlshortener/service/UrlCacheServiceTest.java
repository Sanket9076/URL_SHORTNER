package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UrlCacheServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private UrlCacheService urlCacheService;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.setCacheTtlSeconds(3600L);
        urlCacheService = new UrlCacheService(redisTemplate, properties);
    }

    @Test
    void cachesAndReadsDestinationWithTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("url:dest:abc1234")).thenReturn("https://example.com");

        urlCacheService.cacheDestination("abc1234", "https://example.com");
        verify(valueOperations).set("url:dest:abc1234", "https://example.com", Duration.ofSeconds(3600L));

        Optional<String> cached = urlCacheService.getDestination("abc1234");
        assertThat(cached).contains("https://example.com");
    }

    @Test
    void fallsBackGracefullyWhenRedisThrows() {
        when(redisTemplate.opsForValue()).thenThrow(new QueryTimeoutException("Redis down"));

        Optional<String> cached = urlCacheService.getDestination("abc1234");
        assertThat(cached).isEmpty();
    }

    @Test
    void evictsCacheKey() {
        urlCacheService.evict("abc1234");
        verify(redisTemplate).delete("url:dest:abc1234");
    }
}
