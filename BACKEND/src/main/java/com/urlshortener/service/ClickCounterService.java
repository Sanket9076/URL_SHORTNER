package com.urlshortener.service;

import com.urlshortener.model.ShortUrl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Buffers redirect click increments asynchronously in Redis and flushes them atomically
 * across multiple instances via {@code RENAME}, falling back to direct async MongoDB
 * updates if Redis is unavailable.
 */
@Service
public class ClickCounterService {

    private static final Logger log = LoggerFactory.getLogger(ClickCounterService.class);
    static final String CLICKS_BUFFER_KEY = "url:clicks:buffer";
    static final String CLICKS_FLUSH_PREFIX = "url:clicks:buffer:flush:";

    private final StringRedisTemplate redisTemplate;
    private final MongoTemplate mongoTemplate;
    private final UrlMetrics urlMetrics;

    public ClickCounterService(StringRedisTemplate redisTemplate, MongoTemplate mongoTemplate) {
        this(redisTemplate, mongoTemplate, new UrlMetrics());
    }

    @Autowired
    public ClickCounterService(
            StringRedisTemplate redisTemplate,
            MongoTemplate mongoTemplate,
            ObjectProvider<UrlMetrics> urlMetricsProvider
    ) {
        this(redisTemplate, mongoTemplate, urlMetricsProvider.getIfAvailable(UrlMetrics::new));
    }

    private ClickCounterService(
            StringRedisTemplate redisTemplate,
            MongoTemplate mongoTemplate,
            UrlMetrics urlMetrics
    ) {
        this.redisTemplate = redisTemplate;
        this.mongoTemplate = mongoTemplate;
        this.urlMetrics = urlMetrics;
    }

    @Async("clickTaskExecutor")
    public void recordClick(String shortCode) {
        try {
            redisTemplate.opsForHash().increment(CLICKS_BUFFER_KEY, shortCode, 1L);
            urlMetrics.markClickPending();
        } catch (DataAccessException ex) {
            log.warn("Redis click buffer unavailable for {}, writing directly to MongoDB: {}",
                    shortCode, ex.getMessage());
            incrementMongoClicks(shortCode, 1L);
        }
    }

    @Scheduled(fixedDelayString = "${app.click-flush-interval-ms:10000}")
    public void flushBufferedClicks() {
        String flushingKey = CLICKS_FLUSH_PREFIX + UUID.randomUUID();
        try {
            // Atomically claim the current buffer so concurrent backend instances never flush the same batch.
            Boolean hasKey = redisTemplate.hasKey(CLICKS_BUFFER_KEY);
            if (!Boolean.TRUE.equals(hasKey)) {
                return;
            }
            redisTemplate.rename(CLICKS_BUFFER_KEY, flushingKey);
        } catch (DataAccessException ex) {
            log.debug("Click buffer flush skipped (empty or Redis unavailable): {}", ex.getMessage());
            return;
        }

        long startNanos = System.nanoTime();
        try {
            Map<Object, Object> entries = redisTemplate.opsForHash().entries(flushingKey);
            if (entries != null && !entries.isEmpty()) {
                for (Map.Entry<Object, Object> entry : entries.entrySet()) {
                    String shortCode = String.valueOf(entry.getKey());
                    long delta = parseLong(entry.getValue());
                    if (delta > 0) {
                        incrementMongoClicks(shortCode, delta);
                    }
                }
            }
            redisTemplate.delete(flushingKey);
            urlMetrics.markClickFlushCompleted(System.nanoTime() - startNanos);
        } catch (DataAccessException ex) {
            log.warn("Error draining claimed click buffer {}: {}", flushingKey, ex.getMessage());
        }
    }

    public Map<String, Long> getAllPendingClicks() {
        try {
            Map<Object, Object> entries = redisTemplate.opsForHash().entries(CLICKS_BUFFER_KEY);
            if (entries == null || entries.isEmpty()) {
                return Collections.emptyMap();
            }
            Map<String, Long> pending = new HashMap<>(entries.size());
            for (Map.Entry<Object, Object> entry : entries.entrySet()) {
                long count = parseLong(entry.getValue());
                if (count > 0) {
                    pending.put(String.valueOf(entry.getKey()), count);
                }
            }
            return pending;
        } catch (DataAccessException ex) {
            log.warn("Unable to read pending clicks from Redis: {}", ex.getMessage());
            return Collections.emptyMap();
        }
    }

    public long getPendingClicks(String shortCode) {
        try {
            Object raw = redisTemplate.opsForHash().get(CLICKS_BUFFER_KEY, shortCode);
            return Math.max(0L, parseLong(raw));
        } catch (DataAccessException ex) {
            log.warn("Unable to read pending clicks for {}: {}", shortCode, ex.getMessage());
            return 0L;
        }
    }

    public void clearPendingClicks(String shortCode) {
        try {
            redisTemplate.opsForHash().delete(CLICKS_BUFFER_KEY, shortCode);
        } catch (DataAccessException ex) {
            log.warn("Unable to clear pending clicks for {}: {}", shortCode, ex.getMessage());
        }
    }

    private void incrementMongoClicks(String shortCode, long delta) {
        Query query = Query.query(Criteria.where("short_url").is(shortCode));
        Update update = new Update().inc("clicks", delta);
        mongoTemplate.updateFirst(query, update, ShortUrl.class);
    }

    private static long parseLong(Object value) {
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }
}
