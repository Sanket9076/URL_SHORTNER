package com.urlshortener.dto;

import com.urlshortener.model.User;

/**
 * Public user profile representation returned by auth endpoints (never exposes password hashes).
 */
public record UserResponse(String id, String name, String email, String avatar) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getAvatar());
    }
}
