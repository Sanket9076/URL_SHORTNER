package com.urlshortener.dto;

/**
 * Response returned after creating a shortened URL.
 */
public record CreateShortUrlResponse(String shortUrl, String shortCode, String fullUrl) {
}
