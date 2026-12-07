package com.urlshortener.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/**
 * Request payload for creating a shortened URL with optional slug, expiry, click cap, and password.
 */
public record CreateShortUrlRequest(
        @NotBlank(message = "URL is required")
        String url,

        String slug,

        Instant expiresAt,

        @Min(value = 1, message = "Max clicks must be at least 1")
        Long maxClicks,

        String password
) {
    public CreateShortUrlRequest(String url, String slug) {
        this(url, slug, null, null, null);
    }
}
