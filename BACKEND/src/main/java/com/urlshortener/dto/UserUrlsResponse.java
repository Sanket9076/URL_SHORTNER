package com.urlshortener.dto;

import java.util.List;

/**
 * Wrapper response for listing all shortened URLs owned by the current user.
 */
public record UserUrlsResponse(String message, List<ShortUrlResponse> urls) {
}
