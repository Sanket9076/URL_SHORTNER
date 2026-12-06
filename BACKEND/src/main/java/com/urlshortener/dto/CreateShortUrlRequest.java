package com.urlshortener.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for creating a shortened URL with an optional custom slug.
 */
public record CreateShortUrlRequest(
        @NotBlank(message = "URL is required")
        String url,

        String slug
) {
}
