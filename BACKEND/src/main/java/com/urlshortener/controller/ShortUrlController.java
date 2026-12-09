package com.urlshortener.controller;

import com.urlshortener.dto.CreateShortUrlRequest;
import com.urlshortener.dto.CreateShortUrlResponse;
import com.urlshortener.dto.MessageResponse;
import com.urlshortener.dto.ShortUrlResponse;
import com.urlshortener.dto.UpdateRoutingRulesRequest;
import com.urlshortener.dto.UpdateShortUrlRequest;
import com.urlshortener.dto.UrlAnalyticsResponse;
import com.urlshortener.dto.UserUrlsResponse;
import com.urlshortener.exception.UnauthorizedException;
import com.urlshortener.security.UserPrincipal;
import com.urlshortener.service.AnalyticsService;
import com.urlshortener.service.QrCodeService;
import com.urlshortener.service.ShortUrlService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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
    private final QrCodeService qrCodeService;

    public ShortUrlController(
            ShortUrlService shortUrlService,
            AnalyticsService analyticsService,
            QrCodeService qrCodeService
    ) {
        this.shortUrlService = shortUrlService;
        this.analyticsService = analyticsService;
        this.qrCodeService = qrCodeService;
    }

    @PostMapping("/api/create")
    public ResponseEntity<CreateShortUrlResponse> createShortUrl(
            @Valid @RequestBody CreateShortUrlRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String userId = principal != null ? principal.id() : null;
        boolean usesAdvancedOptions = request.expiresAt() != null
                || request.maxClicks() != null
                || (request.password() != null && !request.password().isBlank());
        if (usesAdvancedOptions && userId == null) {
            throw new UnauthorizedException("Please sign in to use expiry, click limits, or passwords");
        }
        return ResponseEntity.ok(shortUrlService.createShortUrl(request, userId));
    }

    @PatchMapping("/api/urls/{id}")
    public ResponseEntity<ShortUrlResponse> updateDestination(
            @PathVariable String id,
            @Valid @RequestBody UpdateShortUrlRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized");
        }
        return ResponseEntity.ok(shortUrlService.updateDestinationUrl(id, principal.id(), request.url()));
    }

    @PutMapping("/api/urls/{id}/rules")
    public ResponseEntity<ShortUrlResponse> updateRoutingRules(
            @PathVariable String id,
            @Valid @RequestBody UpdateRoutingRulesRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized");
        }
        return ResponseEntity.ok(shortUrlService.updateRoutingRules(id, principal.id(), request.rules()));
    }

    @GetMapping(value = "/api/urls/{id}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> getQrCode(
            @PathVariable String id,
            @RequestParam(defaultValue = "512") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized");
        }
        String fullShortUrl = shortUrlService.getOwnedFullShortUrl(id, principal.id());
        String shortCode = shortUrlService.getOwnedShortCode(id, principal.id());
        byte[] png = qrCodeService.generatePng(fullShortUrl, size);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"qr-" + shortCode + ".png\"")
                .body(png);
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
