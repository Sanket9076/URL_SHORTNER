package com.urlshortener.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.urlshortener.config.AppProperties;
import com.urlshortener.model.RoutingRule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Caches {@code shortCode -> destinationUrl} and smart-link routing rules in Redis
 * with graceful fallback if Redis is temporarily unavailable.
 */
@Service
public class UrlCacheService {

    private static final Logger log = LoggerFactory.getLogger(UrlCacheService.class);
    private static final String KEY_PREFIX = "url:dest:";
    private static final String SMART_KEY_PREFIX = "url:smart:";

    private final StringRedisTemplate redisTemplate;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;

    public UrlCacheService(StringRedisTemplate redisTemplate, AppProperties appProperties) {
        this(redisTemplate, appProperties, new ObjectMapper().registerModule(new JavaTimeModule()));
    }

    @Autowired
    public UrlCacheService(
            StringRedisTemplate redisTemplate,
            AppProperties appProperties,
            ObjectMapper objectMapper
    ) {
        this.redisTemplate = redisTemplate;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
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

    public Optional<CachedSmartLink> getSmartLink(String shortCode) {
        try {
            String raw = redisTemplate.opsForValue().get(SMART_KEY_PREFIX + shortCode);
            if (raw == null || raw.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(raw, CachedSmartLink.class));
        } catch (DataAccessException | JsonProcessingException ex) {
            log.warn("Redis smart-link cache read failed for {}: {}", shortCode, ex.getMessage());
            return Optional.empty();
        }
    }

    public void cacheSmartLink(String shortCode, String defaultUrl, List<RoutingRule> rules) {
        try {
            long ttlSeconds = Math.max(1L, appProperties.getCacheTtlSeconds());
            String payload = objectMapper.writeValueAsString(new CachedSmartLink(defaultUrl, rules));
            redisTemplate.opsForValue().set(
                    SMART_KEY_PREFIX + shortCode,
                    payload,
                    Duration.ofSeconds(ttlSeconds)
            );
        } catch (DataAccessException | JsonProcessingException ex) {
            log.warn("Redis smart-link cache write failed for {}: {}", shortCode, ex.getMessage());
        }
    }

    public void evict(String shortCode) {
        try {
            redisTemplate.delete(KEY_PREFIX + shortCode);
            redisTemplate.delete(SMART_KEY_PREFIX + shortCode);
        } catch (DataAccessException ex) {
            log.warn("Redis cache eviction failed for {}: {}", shortCode, ex.getMessage());
        }
    }

    public record CachedSmartLink(String defaultUrl, List<RoutingRule> rules) {
    }
}
