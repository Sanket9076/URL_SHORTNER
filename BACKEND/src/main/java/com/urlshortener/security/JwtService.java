package com.urlshortener.security;

import com.urlshortener.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;
import java.util.Optional;

/**
 * Issues and verifies HMAC-SHA256 JSON Web Tokens for user authentication.
 */
@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(AppProperties properties) {
        this.signingKey = buildSigningKey(properties.getJwtSecret());
        this.expirationMs = properties.getJwtExpirationMs();
    }

    public String generateToken(String userId) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .subject(userId)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    public Optional<String> extractUserId(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.ofNullable(claims.getSubject());
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private static SecretKey buildSigningKey(String secret) {
        String value = (secret == null || secret.isBlank())
                ? "dev-only-change-this-secret-key-at-least-32-bytes-long"
                : secret;
        byte[] rawBytes = value.getBytes(StandardCharsets.UTF_8);
        if (rawBytes.length >= 32) {
            return Keys.hmacShaKeyFor(rawBytes);
        }
        try {
            byte[] hashed = MessageDigest.getInstance("SHA-256").digest(rawBytes);
            return Keys.hmacShaKeyFor(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
