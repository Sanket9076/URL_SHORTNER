package com.urlshortener.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Atomic Redis Lua sliding-window rate limiter with an in-memory fallback when Redis is unavailable.
 */
@Service
public class RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitService.class);
    private static final String KEY_PREFIX = "ratelimit:";

    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> SLIDING_WINDOW_SCRIPT = buildScript();

    private final StringRedisTemplate redisTemplate;
    private final Clock clock;
    private final Map<String, LocalBucket> localBuckets = new ConcurrentHashMap<>();

    @Autowired
    public RateLimitService(StringRedisTemplate redisTemplate) {
        this(redisTemplate, Clock.systemUTC());
    }

    RateLimitService(StringRedisTemplate redisTemplate, Clock clock) {
        this.redisTemplate = redisTemplate;
        this.clock = clock;
    }

    public RateLimitDecision tryConsume(String key, long capacity, long windowSeconds) {
        long safeCapacity = Math.max(1L, capacity);
        long safeWindowSeconds = Math.max(1L, windowSeconds);
        long windowMs = safeWindowSeconds * 1000L;
        long nowMs = clock.millis();
        String redisKey = KEY_PREFIX + key;
        String member = nowMs + ":" + UUID.randomUUID();

        try {
            @SuppressWarnings("rawtypes")
            List<?> result = redisTemplate.execute(
                    SLIDING_WINDOW_SCRIPT,
                    List.of(redisKey),
                    String.valueOf(nowMs),
                    String.valueOf(windowMs),
                    String.valueOf(safeCapacity),
                    member
            );
            if (result != null && result.size() >= 2) {
                long allowed = toLong(result.get(0));
                long retryAfter = toLong(result.get(1));
                return new RateLimitDecision(allowed == 1L, retryAfter);
            }
            return new RateLimitDecision(true, 0L);
        } catch (DataAccessException ex) {
            log.warn("Redis rate limiter unavailable, using local fallback for {}: {}", key, ex.getMessage());
            return consumeLocally(redisKey, safeCapacity, safeWindowSeconds);
        }
    }

    private RateLimitDecision consumeLocally(String key, long capacity, long windowSeconds) {
        long nowSeconds = clock.instant().getEpochSecond();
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

    @SuppressWarnings("rawtypes")
    private static DefaultRedisScript<List> buildScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setResultType(List.class);
        script.setScriptText("""
                local key = KEYS[1]
                local now = tonumber(ARGV[1])
                local window = tonumber(ARGV[2])
                local capacity = tonumber(ARGV[3])
                local member = ARGV[4]
                redis.call('ZREMRANGEBYSCORE', key, 0, now - window)
                local count = redis.call('ZCARD', key)
                if count >= capacity then
                  local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
                  local retryMs = window
                  if oldest[2] then
                    retryMs = math.max(1000, window - (now - tonumber(oldest[2])))
                  end
                  return {0, math.ceil(retryMs / 1000)}
                end
                redis.call('ZADD', key, now, member)
                redis.call('PEXPIRE', key, window)
                return {1, 0}
                """);
        return script;
    }

    private static long toLong(Object value) {
        if (value instanceof Number num) {
            return num.longValue();
        }
        return Long.parseLong(String.valueOf(value));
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
