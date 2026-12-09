package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import com.urlshortener.dto.CreateShortUrlRequest;
import com.urlshortener.dto.CreateShortUrlResponse;
import com.urlshortener.dto.ShortUrlResponse;
import com.urlshortener.exception.BadRequestException;
import com.urlshortener.exception.ConflictException;
import com.urlshortener.exception.ForbiddenException;
import com.urlshortener.exception.ResourceNotFoundException;
import com.urlshortener.exception.UnauthorizedException;
import com.urlshortener.model.ShortUrl;
import com.urlshortener.repository.ShortUrlRepository;
import com.urlshortener.service.ShortUrlService.RedirectResolution;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShortUrlServiceTest {

    @Mock
    private ShortUrlRepository shortUrlRepository;

    @Mock
    private UrlCacheService urlCacheService;

    @Mock
    private ClickCounterService clickCounterService;

    private ShortUrlService shortUrlService;
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.setBaseUrl("http://localhost:8080/");
        UrlValidationService urlValidationService = new UrlValidationService(properties);
        passwordEncoder = new BCryptPasswordEncoder();
        shortUrlService = new ShortUrlService(
                shortUrlRepository,
                urlCacheService,
                clickCounterService,
                urlValidationService,
                passwordEncoder,
                properties
        );
    }

    @Test
    void createsRandomShortUrlWithoutTrailingDoubleSlashAndWarmsCache() {
        when(shortUrlRepository.existsByShortUrl(any())).thenReturn(false);

        CreateShortUrlResponse response =
                shortUrlService.createShortUrl("https://example.com/path", null, null);

        assertThat(response.shortCode()).hasSize(7);
        assertThat(response.shortUrl()).isEqualTo("http://localhost:8080/" + response.shortCode());
        assertThat(response.fullUrl()).isEqualTo("https://example.com/path");

        ArgumentCaptor<ShortUrl> captor = ArgumentCaptor.forClass(ShortUrl.class);
        verify(shortUrlRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isNull();
        verify(urlCacheService).cacheDestination(response.shortCode(), "https://example.com/path");
    }

    @Test
    void rejectsJavascriptOrNonHttpUrls() {
        assertThatThrownBy(() -> shortUrlService.createShortUrl("javascript:alert(1)", null, null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> shortUrlService.createShortUrl("not-a-url", null, null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void requiresAuthenticationForCustomSlug() {
        assertThatThrownBy(() -> shortUrlService.createShortUrl("https://example.com", "my-slug", null))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void createsCustomSlugForAuthenticatedUserAndRejectsDuplicates() {
        when(shortUrlRepository.existsByShortUrl("my-slug")).thenReturn(false);

        CreateShortUrlResponse response =
                shortUrlService.createShortUrl("https://example.com", "my-slug", "user-1");
        assertThat(response.shortCode()).isEqualTo("my-slug");

        when(shortUrlRepository.existsByShortUrl("taken-slug")).thenReturn(true);
        assertThatThrownBy(() ->
                shortUrlService.createShortUrl("https://example.com", "taken-slug", "user-1"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void rejectsReservedCustomSlugs() {
        assertThatThrownBy(() -> shortUrlService.createShortUrl("https://example.com", "api", "user-1"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void resolveUsesCacheOnHitAndRecordsAsyncClick() {
        when(urlCacheService.getDestination("abc1234")).thenReturn(Optional.of("https://cached.example.com"));

        String destination = shortUrlService.resolveAndIncrementClicks("abc1234");

        assertThat(destination).isEqualTo("https://cached.example.com");
        verify(shortUrlRepository, never()).findByShortUrl("abc1234");
        verify(clickCounterService).recordClick("abc1234");
    }

    @Test
    void resolvePopulatesCacheOnMissAndThrowsNotFoundWhenMissing() {
        when(urlCacheService.getDestination("abc1234")).thenReturn(Optional.empty());
        when(shortUrlRepository.findByShortUrl("abc1234"))
                .thenReturn(Optional.of(new ShortUrl("https://db.example.com", "abc1234", "u1")));

        String destination = shortUrlService.resolveAndIncrementClicks("abc1234");
        assertThat(destination).isEqualTo("https://db.example.com");
        verify(urlCacheService).cacheDestination("abc1234", "https://db.example.com");
        verify(clickCounterService).recordClick("abc1234");

        when(urlCacheService.getDestination("missing")).thenReturn(Optional.empty());
        when(shortUrlRepository.findByShortUrl("missing")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> shortUrlService.resolveAndIncrementClicks("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getUserUrlsIncludesBufferedClicks() {
        ShortUrl url = new ShortUrl("https://example.com", "abc1234", "owner-1");
        url.setId("url-1");
        url.setClicks(10L);
        when(shortUrlRepository.findByUserIdOrderByCreatedAtDesc("owner-1")).thenReturn(List.of(url));
        when(clickCounterService.getAllPendingClicks()).thenReturn(Map.of("abc1234", 4L));

        List<ShortUrlResponse> results = shortUrlService.getUserUrls("owner-1");

        assertThat(results).hasSize(1);
        assertThat(results.get(0).clicks()).isEqualTo(14L);
    }

    @Test
    void deleteUserUrlEnforcesOwnershipAndEvictsCache() {
        ShortUrl url = new ShortUrl("https://example.com", "abc1234", "owner-1");
        url.setId("url-1");
        when(shortUrlRepository.findById("url-1")).thenReturn(Optional.of(url));

        assertThatThrownBy(() -> shortUrlService.deleteUserUrl("url-1", "other-user"))
                .isInstanceOf(ForbiddenException.class);

        shortUrlService.deleteUserUrl("url-1", "owner-1");
        verify(shortUrlRepository).delete(url);
        verify(urlCacheService).evict("abc1234");
        verify(clickCounterService).clearPendingClicks("abc1234");
    }

    @Test
    void enforcesExpiryAndMaxClicks() {
        ShortUrl expired = new ShortUrl("https://example.com", "exp1", "u1");
        expired.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        when(urlCacheService.getDestination("exp1")).thenReturn(Optional.empty());
        when(shortUrlRepository.findByShortUrl("exp1")).thenReturn(Optional.of(expired));

        assertThat(shortUrlService.resolveForRedirect("exp1"))
                .isInstanceOf(RedirectResolution.Expired.class);

        ShortUrl capped = new ShortUrl("https://example.com", "cap1", "u1");
        capped.setMaxClicks(5L);
        capped.setClicks(3L);
        when(urlCacheService.getDestination("cap1")).thenReturn(Optional.empty());
        when(shortUrlRepository.findByShortUrl("cap1")).thenReturn(Optional.of(capped));
        when(clickCounterService.getPendingClicks("cap1")).thenReturn(2L);

        assertThat(shortUrlService.resolveForRedirect("cap1"))
                .isInstanceOf(RedirectResolution.Expired.class);
    }

    @Test
    void requiresPasswordAndUnlocksWithValidBcryptPassword() {
        ShortUrl locked = new ShortUrl("https://secret.example.com", "sec1", "u1");
        locked.setPasswordHash(passwordEncoder.encode("my-secret"));
        when(urlCacheService.getDestination("sec1")).thenReturn(Optional.empty());
        when(shortUrlRepository.findByShortUrl("sec1")).thenReturn(Optional.of(locked));

        assertThat(shortUrlService.resolveForRedirect("sec1"))
                .isInstanceOf(RedirectResolution.PasswordRequired.class);
        assertThat(shortUrlService.unlockAndResolve("sec1", "wrong"))
                .isInstanceOf(RedirectResolution.InvalidPassword.class);
        assertThat(shortUrlService.unlockAndResolve("sec1", "my-secret"))
                .isEqualTo(new RedirectResolution.Redirect("https://secret.example.com"));
        verify(clickCounterService).recordClick("sec1");
    }

    @Test
    void updateDestinationUrlValidatesOwnershipAndEvictsCache() {
        ShortUrl existing = new ShortUrl("https://old.example.com", "edit1", "owner-1");
        existing.setId("url-1");
        when(shortUrlRepository.findById("url-1")).thenReturn(Optional.of(existing));
        when(shortUrlRepository.save(any(ShortUrl.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() ->
                shortUrlService.updateDestinationUrl("url-1", "other", "https://new.example.com"))
                .isInstanceOf(ForbiddenException.class);

        ShortUrlResponse updated =
                shortUrlService.updateDestinationUrl("url-1", "owner-1", "https://new.example.com");
        assertThat(updated.fullUrl()).isEqualTo("https://new.example.com");
        verify(urlCacheService).evict("edit1");
        verify(urlCacheService).cacheDestination("edit1", "https://new.example.com");
    }

    @Test
    void rejectsPastExpiryDateOnCreate() {
        CreateShortUrlRequest request = new CreateShortUrlRequest(
                "https://example.com",
                null,
                Instant.now().minus(5, ChronoUnit.MINUTES),
                null,
                null
        );
        assertThatThrownBy(() -> shortUrlService.createShortUrl(request, "u1"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void retriesAutoGeneratedCodeOnDuplicateKeyAndThrows409OnCustomSlugRace() {
        when(shortUrlRepository.existsByShortUrl(any())).thenReturn(false);
        when(shortUrlRepository.save(any(ShortUrl.class)))
                .thenThrow(new DuplicateKeyException("dup"))
                .thenAnswer(inv -> inv.getArgument(0));

        CreateShortUrlResponse created = shortUrlService.createShortUrl("https://example.com", null, "u1");
        assertThat(created.shortCode()).hasSize(7);

        when(shortUrlRepository.save(any(ShortUrl.class))).thenThrow(new DuplicateKeyException("dup"));
        assertThatThrownBy(() -> shortUrlService.createShortUrl("https://example.com", "my-slug", "u1"))
                .isInstanceOf(ConflictException.class);
    }
}
