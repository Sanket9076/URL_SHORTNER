package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import com.urlshortener.dto.AuthResponse;
import com.urlshortener.dto.LoginRequest;
import com.urlshortener.dto.RegisterRequest;
import com.urlshortener.dto.UserResponse;
import com.urlshortener.exception.ConflictException;
import com.urlshortener.exception.UnauthorizedException;
import com.urlshortener.model.User;
import com.urlshortener.repository.UserRepository;
import com.urlshortener.security.JwtAuthenticationFilter;
import com.urlshortener.security.JwtService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;

/**
 * Handles user registration, credential verification, and auth cookie creation.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AppProperties appProperties;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AppProperties appProperties
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.appProperties = appProperties;
    }

    public AuthResult register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("User already exists");
        }

        User user = new User(
                request.name().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password())
        );
        User saved;
        try {
            saved = userRepository.save(user);
        } catch (DuplicateKeyException ex) {
            throw new ConflictException("User already exists");
        }
        String token = jwtService.generateToken(saved.getId());
        return new AuthResult(token, new AuthResponse("register success", UserResponse.from(saved)));
    }

    public AuthResult login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        String token = jwtService.generateToken(user.getId());
        return new AuthResult(token, new AuthResponse("login success", UserResponse.from(user)));
    }

    public ResponseCookie buildAccessCookie(String token) {
        return ResponseCookie.from(JwtAuthenticationFilter.ACCESS_TOKEN_COOKIE, token)
                .httpOnly(true)
                .secure(appProperties.isCookieSecure())
                .sameSite(appProperties.getCookieSameSite())
                .path("/")
                .maxAge(Duration.ofMillis(appProperties.getJwtExpirationMs()))
                .build();
    }

    public ResponseCookie buildClearCookie() {
        return ResponseCookie.from(JwtAuthenticationFilter.ACCESS_TOKEN_COOKIE, "")
                .httpOnly(true)
                .secure(appProperties.isCookieSecure())
                .sameSite(appProperties.getCookieSameSite())
                .path("/")
                .maxAge(0)
                .build();
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public record AuthResult(String token, AuthResponse response) {
    }
}
