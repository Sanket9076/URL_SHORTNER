package com.urlshortener.dto;

/**
 * Response returned after successful registration or login.
 */
public record AuthResponse(String message, UserResponse user) {
}
