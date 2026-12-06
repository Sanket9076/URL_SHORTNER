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
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URISyntaxException;
import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Business logic for creating, resolving, listing, and deleting shortened URLs.
 */
@Service
public class ShortUrlService {

    private static final String ALPHABET =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final int DEFAULT_CODE_LENGTH = 7;
    private static final int MAX_GENERATION_ATTEMPTS = 5;
    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{3,32}$");
    private static final Set<String> RESERVED_SLUGS = Set.of(
            "api", "auth", "dashboard", "links", "error", "actuator", "favicon.ico"
    );

    private final ShortUrlRepository shortUrlRepository;
    private final MongoTemplate mongoTemplate;
    private final AppProperties appProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    public ShortUrlService(
            ShortUrlRepository shortUrlRepository,
            MongoTemplate mongoTemplate,
            AppProperties appProperties
    ) {
        this.shortUrlRepository = shortUrlRepository;
        this.mongoTemplate = mongoTemplate;
        this.appProperties = appProperties;
    }

    public CreateShortUrlResponse createShortUrl(String rawUrl, String rawSlug, String userId) {
        String validUrl = validateDestinationUrl(rawUrl);
        String shortCode = resolveShortCode(rawSlug, userId);

        ShortUrl entity = new ShortUrl(validUrl, shortCode, userId);
        shortUrlRepository.save(entity);

        return new CreateShortUrlResponse(
                buildFullShortUrl(shortCode),
                shortCode,
                validUrl
        );
    }

    public String resolveAndIncrementClicks(String shortCode) {
        Query query = Query.query(Criteria.where("short_url").is(shortCode));
        Update update = new Update().inc("clicks", 1);
        ShortUrl updated = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                ShortUrl.class
        );
        if (updated == null) {
            throw new ResourceNotFoundException("Short URL not found");
        }
        return updated.getFullUrl();
    }

    public List<ShortUrlResponse> getUserUrls(String userId) {
        return shortUrlRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(ShortUrlResponse::from)
                .toList();
    }

    public void deleteUserUrl(String id, String userId) {
        ShortUrl existing = shortUrlRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Short URL not found"));
        if (userId == null || !userId.equals(existing.getUserId())) {
            throw new ForbiddenException("You do not have permission to delete this link");
        }
        shortUrlRepository.delete(existing);
    }

    private String resolveShortCode(String rawSlug, String userId) {
        if (rawSlug != null && !rawSlug.isBlank()) {
            if (userId == null) {
                throw new UnauthorizedException("Please sign in to create custom slugs");
            }
            String slug = rawSlug.trim();
            if (!SLUG_PATTERN.matcher(slug).matches()) {
                throw new BadRequestException(
                        "Custom slug must be 3-32 characters using letters, numbers, hyphens, or underscores"
                );
            }
            if (RESERVED_SLUGS.contains(slug.toLowerCase(Locale.ROOT))) {
                throw new BadRequestException("This slug is reserved");
            }
            if (shortUrlRepository.existsByShortUrl(slug)) {
                throw new ConflictException("This custom URL already exists");
            }
            return slug;
        }

        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++) {
            String candidate = generateCode(DEFAULT_CODE_LENGTH);
            if (!shortUrlRepository.existsByShortUrl(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate unique short URL code");
    }

    private String generateCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(secureRandom.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    private String validateDestinationUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new BadRequestException("URL is required");
        }
        String trimmed = rawUrl.trim();
        try {
            URI uri = new URI(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null
                    || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
                    || uri.getHost() == null
                    || uri.getHost().isBlank()) {
                throw new BadRequestException("Please provide a valid http:// or https:// URL");
            }
            return trimmed;
        } catch (URISyntaxException ex) {
            throw new BadRequestException("Please provide a valid http:// or https:// URL");
        }
    }

    private String buildFullShortUrl(String shortCode) {
        String base = appProperties.getBaseUrl();
        if (base == null || base.isBlank()) {
            return "/" + shortCode;
        }
        String normalizedBase = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        return normalizedBase + "/" + shortCode;
    }
}
