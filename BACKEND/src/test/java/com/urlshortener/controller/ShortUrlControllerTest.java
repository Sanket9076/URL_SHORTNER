package com.urlshortener.controller;

import com.urlshortener.config.AppProperties;
import com.urlshortener.config.SecurityConfig;
import com.urlshortener.dto.CreateShortUrlResponse;
import com.urlshortener.dto.ShortUrlResponse;
import com.urlshortener.dto.UrlAnalyticsResponse;
import com.urlshortener.exception.ResourceNotFoundException;
import com.urlshortener.model.User;
import com.urlshortener.repository.UserRepository;
import com.urlshortener.security.JwtAuthenticationFilter;
import com.urlshortener.security.JwtService;
import com.urlshortener.security.RateLimitFilter;
import com.urlshortener.security.RateLimitService;
import com.urlshortener.service.AnalyticsService;
import com.urlshortener.service.ShortUrlService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({ShortUrlController.class, RedirectController.class})
@Import({SecurityConfig.class, JwtService.class, JwtAuthenticationFilter.class, RateLimitFilter.class})
@EnableConfigurationProperties(AppProperties.class)
class ShortUrlControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ShortUrlService shortUrlService;

    @MockitoBean
    private AnalyticsService analyticsService;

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
    void createShortUrlReturns429WithRetryAfterWhenRateLimited() throws Exception {
        when(rateLimitService.tryConsume(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(new RateLimitService.RateLimitDecision(false, 45L));

        mockMvc.perform(post("/api/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "45"))
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void createShortUrlAllowsAnonymousRequests() throws Exception {
        when(shortUrlService.createShortUrl("https://example.com", null, null))
                .thenReturn(new CreateShortUrlResponse("http://localhost:8080/Abc1234", "Abc1234", "https://example.com"));

        mockMvc.perform(post("/api/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortUrl").value("http://localhost:8080/Abc1234"))
                .andExpect(jsonPath("$.shortCode").value("Abc1234"));
    }

    @Test
    void userUrlsAndDeleteRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/user/urls"))
                .andExpect(status().isUnauthorized());

        User user = new User("Alice", "alice@example.com", "hashed");
        user.setId("u1");
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(shortUrlService.getUserUrls("u1"))
                .thenReturn(List.of(new ShortUrlResponse("id1", "https://example.com", "abc1234", 5L, Instant.now())));

        String token = jwtService.generateToken("u1");

        mockMvc.perform(get("/api/user/urls")
                        .cookie(new Cookie("accessToken", token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.urls[0].shortUrl").value("abc1234"))
                .andExpect(jsonPath("$.urls[0].clicks").value(5));

        mockMvc.perform(delete("/api/urls/id1")
                        .cookie(new Cookie("accessToken", token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("URL deleted successfully"));

        verify(shortUrlService).deleteUserUrl("id1", "u1");
    }

    @Test
    void redirectReturns302Or404() throws Exception {
        when(shortUrlService.resolveAndIncrementClicks("abc1234"))
                .thenReturn("https://example.com");
        when(shortUrlService.resolveAndIncrementClicks("unknown"))
                .thenThrow(new ResourceNotFoundException("Short URL not found"));

        mockMvc.perform(get("/abc1234"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com"));

        mockMvc.perform(get("/unknown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Short URL not found"));
    }

    @Test
    void getUrlAnalyticsReturnsAggregatedDataForOwner() throws Exception {
        User user = new User("Alice", "alice@example.com", "hashed");
        user.setId("u1");
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(analyticsService.getUrlAnalytics("id1", "u1", null, null, 30))
                .thenReturn(new UrlAnalyticsResponse(
                        "id1",
                        "abc1234",
                        "https://example.com",
                        3L,
                        List.of(new UrlAnalyticsResponse.DailyClickCount("2026-12-07", 3L)),
                        List.of(new UrlAnalyticsResponse.CategoryCount("Direct", 3L)),
                        List.of(new UrlAnalyticsResponse.CategoryCount("IN", 3L)),
                        List.of(new UrlAnalyticsResponse.CategoryCount("Desktop", 3L)),
                        List.of(new UrlAnalyticsResponse.CategoryCount("Chrome", 3L)),
                        List.of(new UrlAnalyticsResponse.CategoryCount("Windows", 3L))
                ));

        String token = jwtService.generateToken("u1");

        mockMvc.perform(get("/api/urls/id1/analytics?days=30")
                        .cookie(new Cookie("accessToken", token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClicks").value(3))
                .andExpect(jsonPath("$.devices[0].name").value("Desktop"));
    }
}
