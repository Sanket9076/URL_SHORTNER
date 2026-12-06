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
        Instant createdAt
) {

    public static ShortUrlResponse from(ShortUrl entity) {
        return new ShortUrlResponse(
                entity.getId(),
                entity.getFullUrl(),
                entity.getShortUrl(),
                entity.getClicks(),
                entity.getCreatedAt()
        );
    }
}
