package com.urlshortener.controller;

import com.urlshortener.config.AppProperties;
import com.urlshortener.config.SecurityConfig;
import com.urlshortener.dto.AuthResponse;
import com.urlshortener.dto.UserResponse;
import com.urlshortener.model.User;
import com.urlshortener.repository.UserRepository;
import com.urlshortener.security.ClientIpResolver;
import com.urlshortener.security.JwtAuthenticationFilter;
import com.urlshortener.security.JwtService;
import com.urlshortener.security.RateLimitFilter;
import com.urlshortener.security.RateLimitService;
import com.urlshortener.service.AuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtService.class, JwtAuthenticationFilter.class, RateLimitFilter.class, ClientIpResolver.class})
@EnableConfigurationProperties(AppProperties.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private RateLimitService rateLimitService;

    @org.junit.jupiter.api.BeforeEach
    void allowRateLimitsByDefault() {
        when(rateLimitService.tryConsume(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(new RateLimitService.RateLimitDecision(true, 0L));
    }

    @Test
    void registerReturnsCookieAndUserPayload() throws Exception {
        UserResponse user = new UserResponse("u1", "Alice", "alice@example.com", User.DEFAULT_AVATAR);
        when(authService.register(any()))
                .thenReturn(new AuthService.AuthResult("jwt-token", new AuthResponse("register success", user)));
        when(authService.buildAccessCookie("jwt-token"))
                .thenReturn(ResponseCookie.from("accessToken", "jwt-token").httpOnly(true).path("/").build());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alice","email":"alice@example.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("accessToken=jwt-token")))
                .andExpect(jsonPath("$.message").value("register success"))
                .andExpect(jsonPath("$.user.email").value("alice@example.com"));
    }

    @Test
    void currentUserRequiresAuthenticationAndAcceptsValidJwtCookie() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Unauthorized"));

        User user = new User("Alice", "alice@example.com", "hashed");
        user.setId("u1");
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        String token = jwtService.generateToken("u1");

        mockMvc.perform(get("/api/auth/me")
                        .cookie(new Cookie("accessToken", token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value("u1"))
                .andExpect(jsonPath("$.user.email").value("alice@example.com"));
    }

    @Test
    void registerRejectsShortPassword() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alice","email":"alice@example.com","password":"123"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }
}
