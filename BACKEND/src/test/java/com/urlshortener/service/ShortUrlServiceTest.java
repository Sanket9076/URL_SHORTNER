package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import com.urlshortener.dto.CreateShortUrlResponse;
import com.urlshortener.dto.ShortUrlResponse;
import com.urlshortener.exception.BadRequestException;
import com.urlshortener.exception.ConflictException;
import com.urlshortener.exception.ForbiddenException;
import com.urlshortener.exception.ResourceNotFoundException;
import com.urlshortener.exception.UnauthorizedException;
import com.urlshortener.model.ShortUrl;
import com.urlshortener.repository.ShortUrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.setBaseUrl("http://localhost:8080/");
        UrlValidationService urlValidationService = new UrlValidationService(properties);
        shortUrlService = new ShortUrlService(
                shortUrlRepository,
                urlCacheService,
                clickCounterService,
                urlValidationService,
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
}
