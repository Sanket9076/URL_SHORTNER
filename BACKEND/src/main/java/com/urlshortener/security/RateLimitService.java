package com.urlshortener.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Redis-backed fixed-window rate limiter with an in-memory fallback when Redis is unavailable.
 */
@Service
public class RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitService.class);
    private static final String KEY_PREFIX = "ratelimit:";

    private final StringRedisTemplate redisTemplate;
    private final Map<String, LocalBucket> localBuckets = new ConcurrentHashMap<>();

    public RateLimitService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public RateLimitDecision tryConsume(String key, long capacity, long windowSeconds) {
        long safeCapacity = Math.max(1L, capacity);
        long safeWindow = Math.max(1L, windowSeconds);
        String redisKey = KEY_PREFIX + key;

        try {
            Long count = redisTemplate.opsForValue().increment(redisKey);
            if (count != null && count == 1L) {
                redisTemplate.expire(redisKey, Duration.ofSeconds(safeWindow));
            }
            if (count != null && count > safeCapacity) {
                Long ttl = redisTemplate.getExpire(redisKey);
                long retryAfter = (ttl != null && ttl > 0) ? ttl : safeWindow;
                return new RateLimitDecision(false, retryAfter);
            }
            return new RateLimitDecision(true, 0L);
        } catch (DataAccessException ex) {
            log.warn("Redis rate limiter unavailable, using local fallback for {}: {}", key, ex.getMessage());
            return consumeLocally(redisKey, safeCapacity, safeWindow);
        }
    }

    private RateLimitDecision consumeLocally(String key, long capacity, long windowSeconds) {
        long nowSeconds = Instant.now().getEpochSecond();
        LocalBucket bucket = localBuckets.compute(key, (k, existing) -> {
            if (existing == null || nowSeconds >= existing.resetEpochSecond) {
                return new LocalBucket(nowSeconds + windowSeconds);
            }
            return existing;
        });
        int current = bucket.count.incrementAndGet();
        if (current > capacity) {
            long retryAfter = Math.max(1L, bucket.resetEpochSecond - nowSeconds);
            return new RateLimitDecision(false, retryAfter);
        }
        return new RateLimitDecision(true, 0L);
    }

    public record RateLimitDecision(boolean allowed, long retryAfterSeconds) {
    }

    private static final class LocalBucket {
        private final long resetEpochSecond;
        private final AtomicInteger count = new AtomicInteger(0);

        private LocalBucket(long resetEpochSecond) {
            this.resetEpochSecond = resetEpochSecond;
        }
    }
}
