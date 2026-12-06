package com.urlshortener.security;

import com.urlshortener.model.User;

/**
 * Authenticated user principal stored in the Spring Security context.
 */
public record UserPrincipal(String id, String name, String email, String avatar) {

    public static UserPrincipal from(User user) {
        return new UserPrincipal(user.getId(), user.getName(), user.getEmail(), user.getAvatar());
    }
}
