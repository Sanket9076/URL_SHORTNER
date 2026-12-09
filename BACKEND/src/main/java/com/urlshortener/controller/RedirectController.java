package com.urlshortener.controller;

import com.urlshortener.dto.ClickMetadata;
import com.urlshortener.security.ClientIpResolver;
import com.urlshortener.service.AnalyticsService;
import com.urlshortener.service.ShortUrlService;
import com.urlshortener.service.ShortUrlService.RedirectResolution;
import com.urlshortener.service.UrlMetrics;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Resolves short codes, enforces expiry / click caps / passwords, records analytics,
 * and issues HTTP 302 redirects.
 */
@RestController
public class RedirectController {

    private final ShortUrlService shortUrlService;
    private final AnalyticsService analyticsService;
    private final ClientIpResolver clientIpResolver;
    private final UrlMetrics urlMetrics;

    public RedirectController(
            ShortUrlService shortUrlService,
            AnalyticsService analyticsService,
            ClientIpResolver clientIpResolver
    ) {
        this(shortUrlService, analyticsService, clientIpResolver, new UrlMetrics());
    }

    @Autowired
    public RedirectController(
            ShortUrlService shortUrlService,
            AnalyticsService analyticsService,
            ClientIpResolver clientIpResolver,
            ObjectProvider<UrlMetrics> urlMetricsProvider
    ) {
        this(
                shortUrlService,
                analyticsService,
                clientIpResolver,
                urlMetricsProvider.getIfAvailable(UrlMetrics::new)
        );
    }

    private RedirectController(
            ShortUrlService shortUrlService,
            AnalyticsService analyticsService,
            ClientIpResolver clientIpResolver,
            UrlMetrics urlMetrics
    ) {
        this.shortUrlService = shortUrlService;
        this.analyticsService = analyticsService;
        this.clientIpResolver = clientIpResolver;
        this.urlMetrics = urlMetrics;
    }

    @GetMapping("/{shortCode:[a-zA-Z0-9_-]+}")
    public ResponseEntity<?> redirect(@PathVariable String shortCode, HttpServletRequest request) {
        long startNanos = System.nanoTime();
        String outcome = "error";
        try {
            String userAgent = request.getHeader(HttpHeaders.USER_AGENT);
            String country = extractCountry(request);
            RedirectResolution resolution = shortUrlService.resolveForRedirect(shortCode, userAgent, country);
            outcome = outcomeTag(resolution);
            return toResponse(shortCode, resolution, request, country);
        } finally {
            urlMetrics.recordRedirectLatency(outcome, System.nanoTime() - startNanos);
        }
    }

    private static String outcomeTag(RedirectResolution resolution) {
        if (resolution instanceof RedirectResolution.Redirect) {
            return "redirect";
        }
        if (resolution instanceof RedirectResolution.Expired) {
            return "expired";
        }
        if (resolution instanceof RedirectResolution.PasswordRequired) {
            return "password_required";
        }
        return "invalid_password";
    }

    @PostMapping(value = "/{shortCode:[a-zA-Z0-9_-]+}/unlock",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<?> unlock(
            @PathVariable String shortCode,
            @RequestParam(required = false) String password,
            HttpServletRequest request
    ) {
        String userAgent = request.getHeader(HttpHeaders.USER_AGENT);
        String country = extractCountry(request);
        return toResponse(
                shortCode,
                shortUrlService.unlockAndResolve(shortCode, password, userAgent, country),
                request,
                country
        );
    }

    private ResponseEntity<?> toResponse(
            String shortCode,
            RedirectResolution result,
            HttpServletRequest request,
            String country
    ) {
        if (result instanceof RedirectResolution.Redirect redirect) {
            analyticsService.recordClickEvent(
                    shortCode,
                    extractMetadata(request, country, redirect.ruleId(), redirect.variantName())
            );
            return ResponseEntity.status(HttpStatus.FOUND)
                    .header(HttpHeaders.LOCATION, redirect.destinationUrl())
                    .build();
        }
        if (result instanceof RedirectResolution.Expired expired) {
            return html(HttpStatus.GONE, LinkPages.expired(expired.reason()));
        }
        if (result instanceof RedirectResolution.InvalidPassword) {
            return html(HttpStatus.UNAUTHORIZED, LinkPages.unlock(shortCode, true));
        }
        return html(HttpStatus.OK, LinkPages.unlock(shortCode, false));
    }

    private static ResponseEntity<String> html(HttpStatus status, String body) {
        return ResponseEntity.status(status).contentType(MediaType.TEXT_HTML).body(body);
    }

    private ClickMetadata extractMetadata(
            HttpServletRequest request,
            String country,
            String ruleId,
            String variantName
    ) {
        return new ClickMetadata(
                request.getHeader(HttpHeaders.REFERER),
                country,
                request.getHeader(HttpHeaders.USER_AGENT),
                clientIpResolver.resolve(request),
                ruleId,
                variantName
        );
    }

    private static String extractCountry(HttpServletRequest request) {
        return firstNonBlank(
                request.getHeader("CF-IPCountry"),
                request.getHeader("X-Vercel-IP-Country"),
                request.getHeader("CloudFront-Viewer-Country"),
                request.getHeader("X-Country-Code")
        );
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
