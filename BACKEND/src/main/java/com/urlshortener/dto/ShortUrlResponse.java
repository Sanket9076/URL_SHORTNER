package com.urlshortener.dto;

import com.urlshortener.model.ShortUrl;

import java.time.Instant;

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
        boolean passwordProtected
) {
    public ShortUrlResponse(String id, String fullUrl, String shortUrl, long clicks, Instant createdAt) {
        this(id, fullUrl, shortUrl, clicks, createdAt, null, null, false);
    }

    public static ShortUrlResponse from(ShortUrl entity) {
        return new ShortUrlResponse(
                entity.getId(),
                entity.getFullUrl(),
                entity.getShortUrl(),
                entity.getClicks(),
                entity.getCreatedAt(),
                entity.getExpiresAt(),
                entity.getMaxClicks(),
                entity.getPasswordHash() != null && !entity.getPasswordHash().isBlank()
        );
    }
}
