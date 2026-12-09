package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import com.urlshortener.dto.LoginRequest;
import com.urlshortener.dto.RegisterRequest;
import com.urlshortener.exception.ConflictException;
import com.urlshortener.exception.UnauthorizedException;
import com.urlshortener.model.User;
import com.urlshortener.repository.UserRepository;
import com.urlshortener.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private AuthService authService;
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.setJwtSecret("test-secret-key-with-more-than-32-characters");
        properties.setJwtExpirationMs(3_600_000L);
        passwordEncoder = new BCryptPasswordEncoder();
        JwtService jwtService = new JwtService(properties);
        authService = new AuthService(userRepository, passwordEncoder, jwtService, properties);
    }

    @Test
    void registersUserWithNormalizedEmailAndToken() {
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId("user-123");
            return user;
        });

        AuthService.AuthResult result =
                authService.register(new RegisterRequest("Alice", "Alice@Example.com", "secret123"));

        assertThat(result.token()).isNotBlank();
        assertThat(result.response().message()).isEqualTo("register success");
        assertThat(result.response().user().email()).isEqualTo("alice@example.com");
        assertThat(result.response().user().id()).isEqualTo("user-123");
    }

    @Test
    void rejectsDuplicateRegistration() {
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() ->
                authService.register(new RegisterRequest("Alice", "alice@example.com", "secret123")))
                .isInstanceOf(ConflictException.class);

        when(userRepository.existsByEmail("race@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenThrow(new DuplicateKeyException("dup"));
        assertThatThrownBy(() ->
                authService.register(new RegisterRequest("Race", "race@example.com", "secret123")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void loginVerifiesPassword() {
        User user = new User("Alice", "alice@example.com", passwordEncoder.encode("secret123"));
        user.setId("user-123");
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));

        AuthService.AuthResult result =
                authService.login(new LoginRequest("alice@example.com", "secret123"));
        assertThat(result.token()).isNotBlank();

        assertThatThrownBy(() ->
                authService.login(new LoginRequest("alice@example.com", "wrong-pass")))
                .isInstanceOf(UnauthorizedException.class);
    }
}
