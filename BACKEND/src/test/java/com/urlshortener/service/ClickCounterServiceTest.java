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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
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
    void flushBufferedClicksClaimsViaAtomicRenameAndDeletesBatchKey() {
        when(redisTemplate.hasKey(ClickCounterService.CLICKS_BUFFER_KEY)).thenReturn(true);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.entries(startsWith(ClickCounterService.CLICKS_FLUSH_PREFIX)))
                .thenReturn(Map.of("abc1234", "5"));

        clickCounterService.flushBufferedClicks();

        verify(redisTemplate).rename(eq(ClickCounterService.CLICKS_BUFFER_KEY), startsWith(ClickCounterService.CLICKS_FLUSH_PREFIX));
        verify(mongoTemplate).updateFirst(any(Query.class), any(Update.class), eq(ShortUrl.class));
        verify(redisTemplate).delete(startsWith(ClickCounterService.CLICKS_FLUSH_PREFIX));
    }

    @Test
    void flushSkipsGracefullyWhenAnotherInstanceAlreadyRenamedKey() {
        when(redisTemplate.hasKey(ClickCounterService.CLICKS_BUFFER_KEY)).thenReturn(true);
        doThrow(new QueryTimeoutException("ERR no such key"))
                .when(redisTemplate).rename(eq(ClickCounterService.CLICKS_BUFFER_KEY), anyString());

        clickCounterService.flushBufferedClicks();

        verify(mongoTemplate, never()).updateFirst(any(Query.class), any(Update.class), eq(ShortUrl.class));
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
