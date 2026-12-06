package com.urlshortener.controller;

import com.urlshortener.dto.CreateShortUrlRequest;
import com.urlshortener.dto.CreateShortUrlResponse;
import com.urlshortener.dto.MessageResponse;
import com.urlshortener.dto.UserUrlsResponse;
import com.urlshortener.exception.UnauthorizedException;
import com.urlshortener.security.UserPrincipal;
import com.urlshortener.service.ShortUrlService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for creating, listing, and deleting shortened URLs.
 */
@RestController
public class ShortUrlController {

    private final ShortUrlService shortUrlService;

    public ShortUrlController(ShortUrlService shortUrlService) {
        this.shortUrlService = shortUrlService;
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
