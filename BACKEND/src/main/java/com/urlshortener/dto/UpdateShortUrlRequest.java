package com.urlshortener.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for updating the destination URL of an owned short link.
 */
public record UpdateShortUrlRequest(
        @NotBlank(message = "Destination URL is required")
        String url
) {
}
