package com.urlshortener.controller;

import com.urlshortener.dto.ClickMetadata;
import com.urlshortener.service.AnalyticsService;
import com.urlshortener.service.ShortUrlService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Resolves short URL slugs, records anonymized click analytics, and issues HTTP 302 redirects.
 */
@RestController
public class RedirectController {

    private final ShortUrlService shortUrlService;
    private final AnalyticsService analyticsService;

    public RedirectController(ShortUrlService shortUrlService, AnalyticsService analyticsService) {
        this.shortUrlService = shortUrlService;
        this.analyticsService = analyticsService;
    }

    @GetMapping("/{shortCode:[a-zA-Z0-9_-]+}")
    public ResponseEntity<Void> redirect(
            @PathVariable String shortCode,
            HttpServletRequest request
    ) {
        String destination = shortUrlService.resolveAndIncrementClicks(shortCode);
        analyticsService.recordClickEvent(shortCode, extractMetadata(request));
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, destination)
                .build();
    }

    private static ClickMetadata extractMetadata(HttpServletRequest request) {
        String referrer = request.getHeader(HttpHeaders.REFERER);
        String userAgent = request.getHeader(HttpHeaders.USER_AGENT);
        String country = firstNonBlank(
                request.getHeader("CF-IPCountry"),
                request.getHeader("X-Vercel-IP-Country"),
                request.getHeader("CloudFront-Viewer-Country"),
                request.getHeader("X-Country-Code")
        );
        String clientIp = extractClientIp(request);
        return new ClickMetadata(referrer, country, userAgent, clientIp);
    }

    private static String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}
