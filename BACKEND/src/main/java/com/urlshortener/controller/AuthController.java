package com.urlshortener.controller;

import com.urlshortener.dto.AuthResponse;
import com.urlshortener.dto.LoginRequest;
import com.urlshortener.dto.MessageResponse;
import com.urlshortener.dto.RegisterRequest;
import com.urlshortener.dto.UserResponse;
import com.urlshortener.exception.UnauthorizedException;
import com.urlshortener.security.UserPrincipal;
import com.urlshortener.service.AuthService;
import com.urlshortener.service.AuthService.AuthResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST endpoints for user registration, authentication, logout, and session inspection.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthResult result = authService.register(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authService.buildAccessCookie(result.token()).toString())
                .body(result.response());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResult result = authService.login(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authService.buildAccessCookie(result.token()).toString())
                .body(result.response());
    }

    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout() {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authService.buildClearCookie().toString())
                .body(new MessageResponse("logout success"));
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, UserResponse>> currentUser(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized");
        }
        UserResponse user = new UserResponse(
                principal.id(),
                principal.name(),
                principal.email(),
                principal.avatar()
        );
        return ResponseEntity.ok(Map.of("user", user));
    }
}
