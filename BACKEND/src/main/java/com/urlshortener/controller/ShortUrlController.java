package com.urlshortener.controller;

import com.urlshortener.dto.CreateShortUrlRequest;
import com.urlshortener.dto.CreateShortUrlResponse;
import com.urlshortener.dto.MessageResponse;
import com.urlshortener.dto.UrlAnalyticsResponse;
import com.urlshortener.dto.UserUrlsResponse;
import com.urlshortener.exception.UnauthorizedException;
import com.urlshortener.security.UserPrincipal;
import com.urlshortener.service.AnalyticsService;
import com.urlshortener.service.ShortUrlService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * REST endpoints for creating, listing, analyzing, and deleting shortened URLs.
 */
@RestController
public class ShortUrlController {

    private final ShortUrlService shortUrlService;
    private final AnalyticsService analyticsService;

    public ShortUrlController(ShortUrlService shortUrlService, AnalyticsService analyticsService) {
        this.shortUrlService = shortUrlService;
        this.analyticsService = analyticsService;
    }

    @PostMapping("/api/create")
    public ResponseEntity<CreateShortUrlResponse> createShortUrl(
            @Valid @RequestBody CreateShortUrlRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String userId = principal != null ? principal.id() : null;
        CreateShortUrlResponse response =
                shortUrlService.createShortUrl(request.url(), request.slug(), userId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/api/user/urls")
    public ResponseEntity<UserUrlsResponse> getUserUrls(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized");
        }
        return ResponseEntity.ok(
                new UserUrlsResponse("success", shortUrlService.getUserUrls(principal.id()))
        );
    }

    @GetMapping("/api/urls/{id}/analytics")
    public ResponseEntity<UrlAnalyticsResponse> getUrlAnalytics(
            @PathVariable String id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) Integer days,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized");
        }
        return ResponseEntity.ok(
                analyticsService.getUrlAnalytics(id, principal.id(), from, to, days)
        );
    }

    @DeleteMapping("/api/urls/{id}")
    public ResponseEntity<MessageResponse> deleteUrl(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized");
        }
        shortUrlService.deleteUserUrl(id, principal.id());
        return ResponseEntity.ok(new MessageResponse("URL deleted successfully"));
    }
}
