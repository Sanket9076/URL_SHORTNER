package com.urlshortener.service;

import com.urlshortener.model.ShortUrl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClickCounterServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    @Mock
    private MongoTemplate mongoTemplate;

    private ClickCounterService clickCounterService;

    @BeforeEach
    void setUp() {
        clickCounterService = new ClickCounterService(redisTemplate, mongoTemplate);
    }

    @Test
    void recordClickBuffersInRedisHash() {
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);

        clickCounterService.recordClick("abc1234");

        verify(hashOperations).increment(ClickCounterService.CLICKS_BUFFER_KEY, "abc1234", 1L);
    }

    @Test
    void recordClickFallsBackToMongoWhenRedisFails() {
        when(redisTemplate.opsForHash()).thenThrow(new QueryTimeoutException("Redis down"));

        clickCounterService.recordClick("abc1234");

        verify(mongoTemplate).updateFirst(any(Query.class), any(Update.class), eq(ShortUrl.class));
    }

    @Test
    void flushBufferedClicksPersistsToMongoAndSubtractsDelta() {
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.entries(ClickCounterService.CLICKS_BUFFER_KEY))
                .thenReturn(Map.of("abc1234", "5"));
        when(hashOperations.increment(ClickCounterService.CLICKS_BUFFER_KEY, "abc1234", -5L))
                .thenReturn(0L);

        clickCounterService.flushBufferedClicks();

        verify(mongoTemplate).updateFirst(any(Query.class), any(Update.class), eq(ShortUrl.class));
        verify(hashOperations).increment(ClickCounterService.CLICKS_BUFFER_KEY, "abc1234", -5L);
        verify(hashOperations).delete(ClickCounterService.CLICKS_BUFFER_KEY, "abc1234");
    }

    @Test
    void getAllPendingClicksParsesBuffer() {
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.entries(ClickCounterService.CLICKS_BUFFER_KEY))
                .thenReturn(Map.of("abc1234", "3", "xyz", "0"));

        Map<String, Long> pending = clickCounterService.getAllPendingClicks();
        assertThat(pending).containsExactly(Map.entry("abc1234", 3L));
    }
}
