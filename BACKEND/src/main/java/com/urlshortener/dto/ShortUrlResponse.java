package com.urlshortener.dto;

import com.urlshortener.model.ShortUrl;

import java.time.Instant;
import java.util.List;

/**
 * Response representation of a user's shortened URL entry.
 */
public record ShortUrlResponse(
        String id,
        String fullUrl,
        String shortUrl,
        long clicks,
        Instant createdAt,
        Instant expiresAt,
        Long maxClicks,
        boolean passwordProtected,
        List<RoutingRuleDto> routingRules
) {
    public ShortUrlResponse(String id, String fullUrl, String shortUrl, long clicks, Instant createdAt) {
        this(id, fullUrl, shortUrl, clicks, createdAt, null, null, false, List.of());
    }

    public ShortUrlResponse(
            String id,
            String fullUrl,
            String shortUrl,
            long clicks,
            Instant createdAt,
            Instant expiresAt,
            Long maxClicks,
            boolean passwordProtected
    ) {
        this(id, fullUrl, shortUrl, clicks, createdAt, expiresAt, maxClicks, passwordProtected, List.of());
    }

    public static ShortUrlResponse from(ShortUrl entity) {
        List<RoutingRuleDto> rules = entity.getRoutingRules() == null
                ? List.of()
                : entity.getRoutingRules().stream().map(RoutingRuleDto::from).toList();
        return new ShortUrlResponse(
                entity.getId(),
                entity.getFullUrl(),
                entity.getShortUrl(),
                entity.getClicks(),
                entity.getCreatedAt(),
                entity.getExpiresAt(),
                entity.getMaxClicks(),
                entity.getPasswordHash() != null && !entity.getPasswordHash().isBlank(),
                rules
        );
    }
}
