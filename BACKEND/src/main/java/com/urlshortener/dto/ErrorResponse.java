package com.urlshortener.dto;

/**
 * Standardized error response payload.
 */
public record ErrorResponse(boolean success, String message) {
}
