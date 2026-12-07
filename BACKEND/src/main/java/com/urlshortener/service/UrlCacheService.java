package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * Caches {@code shortCode -> destinationUrl} mappings in Redis with graceful fallback
 * if Redis is temporarily unavailable.
 */
@Service
public class UrlCacheService {

    private static final Logger log = LoggerFactory.getLogger(UrlCacheService.class);
    private static final String KEY_PREFIX = "url:dest:";

    private final StringRedisTemplate redisTemplate;
    private final AppProperties appProperties;

    public UrlCacheService(StringRedisTemplate redisTemplate, AppProperties appProperties) {
        this.redisTemplate = redisTemplate;
        this.appProperties = appProperties;
    }

    public Optional<String> getDestination(String shortCode) {
        try {
            return Optional.ofNullable(redisTemplate.opsForValue().get(KEY_PREFIX + shortCode));
        } catch (DataAccessException ex) {
            log.warn("Redis cache read failed for {}: {}", shortCode, ex.getMessage());
            return Optional.empty();
        }
    }

    public void cacheDestination(String shortCode, String destinationUrl) {
        try {
            long ttlSeconds = Math.max(1L, appProperties.getCacheTtlSeconds());
            redisTemplate.opsForValue().set(
                    KEY_PREFIX + shortCode,
                    destinationUrl,
                    Duration.ofSeconds(ttlSeconds)
            );
        } catch (DataAccessException ex) {
            log.warn("Redis cache write failed for {}: {}", shortCode, ex.getMessage());
        }
    }

    public void evict(String shortCode) {
        try {
            redisTemplate.delete(KEY_PREFIX + shortCode);
        } catch (DataAccessException ex) {
            log.warn("Redis cache eviction failed for {}: {}", shortCode, ex.getMessage());
        }
    }
}
