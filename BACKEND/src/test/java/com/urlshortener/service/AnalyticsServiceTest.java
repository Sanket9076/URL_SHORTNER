package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import com.urlshortener.dto.ClickMetadata;
import com.urlshortener.dto.UrlAnalyticsResponse;
import com.urlshortener.exception.ForbiddenException;
import com.urlshortener.model.ClickEvent;
import com.urlshortener.model.ShortUrl;
import com.urlshortener.repository.ClickEventRepository;
import com.urlshortener.repository.ShortUrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private ClickEventRepository clickEventRepository;

    @Mock
    private ShortUrlRepository shortUrlRepository;

    private AnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.setAnalyticsSalt("test-salt");
        analyticsService = new AnalyticsService(clickEventRepository, shortUrlRepository, properties);
    }

    @Test
    void recordClickEventHashesIpAndNeverStoresRawIp() {
        ClickMetadata metadata = new ClickMetadata(
                "https://github.com/Sanket9076/URL_SHORTNER",
                "in",
                "Mozilla/5.0 (Windows NT 10.0) Chrome/125.0.0.0 Safari/537.36",
                "203.0.113.42"
        );

        analyticsService.recordClickEvent("abc1234", metadata);

        ArgumentCaptor<ClickEvent> captor = ArgumentCaptor.forClass(ClickEvent.class);
        verify(clickEventRepository).save(captor.capture());

        ClickEvent saved = captor.getValue();
        assertThat(saved.getShortCode()).isEqualTo("abc1234");
        assertThat(saved.getReferrer()).isEqualTo("github.com");
        assertThat(saved.getCountry()).isEqualTo("IN");
        assertThat(saved.getDeviceType()).isEqualTo("Desktop");
        assertThat(saved.getBrowser()).isEqualTo("Chrome");
        assertThat(saved.getOs()).isEqualTo("Windows");
        assertThat(saved.getIpHash()).isNotBlank().doesNotContain("203.0.113.42");
    }

    @Test
    void getUrlAnalyticsAggregatesMetricsAndEnforcesOwnership() {
        ShortUrl shortUrl = new ShortUrl("https://example.com", "abc1234", "owner-1");
        shortUrl.setId("url-1");
        when(shortUrlRepository.findById("url-1")).thenReturn(Optional.of(shortUrl));

        assertThatThrownBy(() -> analyticsService.getUrlAnalytics("url-1", "other-user", null, null, 30))
                .isInstanceOf(ForbiddenException.class);

        Instant ts1 = Instant.parse("2026-12-01T10:00:00Z");
        Instant ts2 = Instant.parse("2026-12-01T14:00:00Z");
        when(clickEventRepository.findByShortCodeAndTimestampBetweenOrderByTimestampAsc(
                eq("abc1234"), any(), any()))
                .thenReturn(List.of(
                        new ClickEvent("abc1234", ts1, "github.com", "IN", "Desktop", "Chrome", "Windows", "h1"),
                        new ClickEvent("abc1234", ts2, "Direct", "US", "Mobile", "Safari", "iOS", "h2")
                ));

        UrlAnalyticsResponse response =
                analyticsService.getUrlAnalytics("url-1", "owner-1", null, null, 30);

        assertThat(response.totalClicks()).isEqualTo(2);
        assertThat(response.clicksOverTime()).hasSize(1);
        assertThat(response.clicksOverTime().get(0).clicks()).isEqualTo(2);
        assertThat(response.devices()).hasSize(2);
        assertThat(response.countries()).hasSize(2);
    }
}
