package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import com.urlshortener.dto.CreateShortUrlResponse;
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
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShortUrlServiceTest {

    @Mock
    private ShortUrlRepository shortUrlRepository;

    @Mock
    private MongoTemplate mongoTemplate;

    private ShortUrlService shortUrlService;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.setBaseUrl("http://localhost:8080/");
        shortUrlService = new ShortUrlService(shortUrlRepository, mongoTemplate, properties);
    }

    @Test
    void createsRandomShortUrlWithoutTrailingDoubleSlash() {
        when(shortUrlRepository.existsByShortUrl(any())).thenReturn(false);

        CreateShortUrlResponse response =
                shortUrlService.createShortUrl("https://example.com/path", null, null);

        assertThat(response.shortCode()).hasSize(7);
        assertThat(response.shortUrl()).isEqualTo("http://localhost:8080/" + response.shortCode());
        assertThat(response.fullUrl()).isEqualTo("https://example.com/path");

        ArgumentCaptor<ShortUrl> captor = ArgumentCaptor.forClass(ShortUrl.class);
        verify(shortUrlRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isNull();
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
    void resolveAndIncrementClicksThrowsNotFoundWhenMissing() {
        when(mongoTemplate.findAndModify(
                any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(ShortUrl.class)))
                .thenReturn(null);

        assertThatThrownBy(() -> shortUrlService.resolveAndIncrementClicks("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteUserUrlEnforcesOwnership() {
        ShortUrl url = new ShortUrl("https://example.com", "abc1234", "owner-1");
        url.setId("url-1");
        when(shortUrlRepository.findById("url-1")).thenReturn(Optional.of(url));

        assertThatThrownBy(() -> shortUrlService.deleteUserUrl("url-1", "other-user"))
                .isInstanceOf(ForbiddenException.class);

        shortUrlService.deleteUserUrl("url-1", "owner-1");
        verify(shortUrlRepository).delete(url);
    }
}
