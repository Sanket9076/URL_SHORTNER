package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import com.urlshortener.dto.CreateShortUrlRequest;
import com.urlshortener.dto.CreateShortUrlResponse;
import com.urlshortener.dto.RoutingRuleDto;
import com.urlshortener.dto.ShortUrlResponse;
import com.urlshortener.model.RoutingRule;
import com.urlshortener.service.SmartRoutingService.RoutingDecision;
import com.urlshortener.service.UrlCacheService.CachedSmartLink;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import com.urlshortener.exception.BadRequestException;
import com.urlshortener.exception.ConflictException;
import com.urlshortener.exception.ForbiddenException;
import com.urlshortener.exception.ResourceNotFoundException;
import com.urlshortener.exception.UnauthorizedException;
import com.urlshortener.model.ShortUrl;
import com.urlshortener.repository.ShortUrlRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Business logic for creating, resolving, updating, generating QR codes, and deleting shortened URLs.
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
    private final UrlCacheService urlCacheService;
    private final ClickCounterService clickCounterService;
    private final UrlValidationService urlValidationService;
    private final SmartRoutingService smartRoutingService;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;
    private final UrlMetrics urlMetrics;
    private final SecureRandom secureRandom = new SecureRandom();

    public ShortUrlService(
            ShortUrlRepository shortUrlRepository,
            UrlCacheService urlCacheService,
            ClickCounterService clickCounterService,
            UrlValidationService urlValidationService,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties
    ) {
        this(
                shortUrlRepository,
                urlCacheService,
                clickCounterService,
                urlValidationService,
                new SmartRoutingService(urlValidationService),
                passwordEncoder,
                appProperties,
                new UrlMetrics()
        );
    }

    @Autowired
    public ShortUrlService(
            ShortUrlRepository shortUrlRepository,
            UrlCacheService urlCacheService,
            ClickCounterService clickCounterService,
            UrlValidationService urlValidationService,
            SmartRoutingService smartRoutingService,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties,
            ObjectProvider<UrlMetrics> urlMetricsProvider
    ) {
        this(
                shortUrlRepository,
                urlCacheService,
                clickCounterService,
                urlValidationService,
                smartRoutingService,
                passwordEncoder,
                appProperties,
                urlMetricsProvider.getIfAvailable(UrlMetrics::new)
        );
    }

    private ShortUrlService(
            ShortUrlRepository shortUrlRepository,
            UrlCacheService urlCacheService,
            ClickCounterService clickCounterService,
            UrlValidationService urlValidationService,
            SmartRoutingService smartRoutingService,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties,
            UrlMetrics urlMetrics
    ) {
        this.shortUrlRepository = shortUrlRepository;
        this.urlCacheService = urlCacheService;
        this.clickCounterService = clickCounterService;
        this.urlValidationService = urlValidationService;
        this.smartRoutingService = smartRoutingService;
        this.passwordEncoder = passwordEncoder;
        this.appProperties = appProperties;
        this.urlMetrics = urlMetrics;
    }

    public CreateShortUrlResponse createShortUrl(String rawUrl, String rawSlug, String userId) {
        return createShortUrl(new CreateShortUrlRequest(rawUrl, rawSlug), userId);
    }

    public CreateShortUrlResponse createShortUrl(CreateShortUrlRequest request, String userId) {
        String validUrl = urlValidationService.validateAndNormalize(request.url());

        if (request.expiresAt() != null && !request.expiresAt().isAfter(Instant.now())) {
            throw new BadRequestException("Expiry date must be in the future");
        }
        if (request.maxClicks() != null && request.maxClicks() < 1) {
            throw new BadRequestException("Max clicks must be at least 1");
        }

        boolean hasCustomSlug = request.slug() != null && !request.slug().isBlank();
        ShortUrl saved = saveWithCollisionRetry(request, validUrl, userId, hasCustomSlug);

        // Only cache unrestricted links directly so expiry, max-clicks, and password checks always run.
        if (!saved.hasRestrictions()) {
            if (saved.hasRoutingRules()) {
                urlCacheService.cacheSmartLink(saved.getShortUrl(), validUrl, saved.getRoutingRules());
            } else {
                urlCacheService.cacheDestination(saved.getShortUrl(), validUrl);
            }
        }

        return new CreateShortUrlResponse(
                buildFullShortUrl(saved.getShortUrl()),
                saved.getShortUrl(),
                validUrl
        );
    }

    private ShortUrl saveWithCollisionRetry(
            CreateShortUrlRequest request,
            String validUrl,
            String userId,
            boolean hasCustomSlug
    ) {
        int attempts = hasCustomSlug ? 1 : MAX_GENERATION_ATTEMPTS;
        for (int attempt = 0; attempt < attempts; attempt++) {
            String shortCode = resolveShortCode(request.slug(), userId);
            ShortUrl entity = new ShortUrl(validUrl, shortCode, userId);
            entity.setExpiresAt(request.expiresAt());
            entity.setMaxClicks(request.maxClicks());
            if (request.password() != null && !request.password().isBlank()) {
                entity.setPasswordHash(passwordEncoder.encode(request.password()));
            }
            try {
                shortUrlRepository.save(entity);
                return entity;
            } catch (DuplicateKeyException ex) {
                if (hasCustomSlug) {
                    throw new ConflictException("This custom URL already exists");
                }
            }
        }
        throw new IllegalStateException("Unable to generate unique short URL code after retries");
    }

    public String resolveAndIncrementClicks(String shortCode) {
        RedirectResolution resolution = resolveForRedirect(shortCode);
        if (resolution instanceof RedirectResolution.Redirect redirect) {
            return redirect.destinationUrl();
        }
        throw new ResourceNotFoundException("Short URL not found");
    }

    public RedirectResolution resolveForRedirect(String shortCode) {
        return resolveForRedirect(shortCode, null, null);
    }

    public RedirectResolution resolveForRedirect(String shortCode, String userAgent, String country) {
        Optional<String> cached = urlCacheService.getDestination(shortCode);
        if (cached.isPresent()) {
            urlMetrics.recordCacheHit();
            clickCounterService.recordClick(shortCode);
            return new RedirectResolution.Redirect(cached.get());
        }

        Optional<CachedSmartLink> cachedSmart = urlCacheService.getSmartLink(shortCode);
        if (cachedSmart.isPresent()) {
            urlMetrics.recordCacheHit();
            CachedSmartLink smart = cachedSmart.get();
            RoutingDecision decision = smartRoutingService.resolve(
                    smart.defaultUrl(), smart.rules(), userAgent, country
            );
            clickCounterService.recordClick(shortCode);
            return new RedirectResolution.Redirect(
                    decision.destinationUrl(), decision.ruleId(), decision.variantName()
            );
        }

        urlMetrics.recordCacheMiss();
        ShortUrl entity = shortUrlRepository.findByShortUrl(shortCode)
                .orElseThrow(() -> new ResourceNotFoundException("Short URL not found"));

        RedirectResolution restrictionResult = checkRestrictions(entity);
        if (restrictionResult != null) {
            return restrictionResult;
        }

        if (!entity.hasRestrictions()) {
            if (entity.hasRoutingRules()) {
                urlCacheService.cacheSmartLink(shortCode, entity.getFullUrl(), entity.getRoutingRules());
            } else {
                urlCacheService.cacheDestination(shortCode, entity.getFullUrl());
            }
        }

        RoutingDecision decision = smartRoutingService.resolve(
                entity.getFullUrl(), entity.getRoutingRules(), userAgent, country
        );
        clickCounterService.recordClick(shortCode);
        return new RedirectResolution.Redirect(
                decision.destinationUrl(), decision.ruleId(), decision.variantName()
        );
    }

    public RedirectResolution unlockAndResolve(String shortCode, String rawPassword) {
        return unlockAndResolve(shortCode, rawPassword, null, null);
    }

    public RedirectResolution unlockAndResolve(
            String shortCode,
            String rawPassword,
            String userAgent,
            String country
    ) {
        ShortUrl entity = shortUrlRepository.findByShortUrl(shortCode)
                .orElseThrow(() -> new ResourceNotFoundException("Short URL not found"));

        if (isExpired(entity)) {
            return new RedirectResolution.Expired("This link has expired.");
        }
        if (isMaxClicksReached(entity)) {
            return new RedirectResolution.Expired("This link has reached its maximum click limit.");
        }

        String hash = entity.getPasswordHash();
        if (hash != null && !hash.isBlank()) {
            if (rawPassword == null || !passwordEncoder.matches(rawPassword, hash)) {
                return new RedirectResolution.InvalidPassword(shortCode);
            }
        }

        RoutingDecision decision = smartRoutingService.resolve(
                entity.getFullUrl(), entity.getRoutingRules(), userAgent, country
        );
        clickCounterService.recordClick(shortCode);
        return new RedirectResolution.Redirect(
                decision.destinationUrl(), decision.ruleId(), decision.variantName()
        );
    }

    public List<ShortUrlResponse> getUserUrls(String userId) {
        Map<String, Long> pendingClicks = clickCounterService.getAllPendingClicks();
        return shortUrlRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(entity -> toResponse(entity, pendingClicks.getOrDefault(entity.getShortUrl(), 0L)))
                .toList();
    }

    public ShortUrlResponse updateDestinationUrl(String id, String userId, String newUrl) {
        ShortUrl existing = getOwnedUrl(id, userId);
        String validUrl = urlValidationService.validateAndNormalize(newUrl);
        existing.setFullUrl(validUrl);
        ShortUrl saved = shortUrlRepository.save(existing);

        refreshCache(saved);

        long buffered = clickCounterService.getPendingClicks(saved.getShortUrl());
        return toResponse(saved, buffered);
    }

    public ShortUrlResponse updateRoutingRules(String id, String userId, List<RoutingRuleDto> rules) {
        ShortUrl existing = getOwnedUrl(id, userId);
        List<RoutingRule> normalized = smartRoutingService.validateAndNormalize(rules);
        existing.setRoutingRules(normalized);
        ShortUrl saved = shortUrlRepository.save(existing);

        refreshCache(saved);

        long buffered = clickCounterService.getPendingClicks(saved.getShortUrl());
        return toResponse(saved, buffered);
    }

    private void refreshCache(ShortUrl saved) {
        urlCacheService.evict(saved.getShortUrl());
        if (!saved.hasRestrictions()) {
            if (saved.hasRoutingRules()) {
                urlCacheService.cacheSmartLink(saved.getShortUrl(), saved.getFullUrl(), saved.getRoutingRules());
            } else {
                urlCacheService.cacheDestination(saved.getShortUrl(), saved.getFullUrl());
            }
        }
    }

    private static ShortUrlResponse toResponse(ShortUrl entity, long bufferedClicks) {
        List<RoutingRuleDto> ruleDtos = entity.getRoutingRules() == null
                ? List.of()
                : entity.getRoutingRules().stream().map(RoutingRuleDto::from).toList();
        return new ShortUrlResponse(
                entity.getId(),
                entity.getFullUrl(),
                entity.getShortUrl(),
                entity.getClicks() + bufferedClicks,
                entity.getCreatedAt(),
                entity.getExpiresAt(),
                entity.getMaxClicks(),
                entity.getPasswordHash() != null && !entity.getPasswordHash().isBlank(),
                ruleDtos
        );
    }

    public String getOwnedFullShortUrl(String id, String userId) {
        ShortUrl existing = getOwnedUrl(id, userId);
        return buildFullShortUrl(existing.getShortUrl());
    }

    public String getOwnedShortCode(String id, String userId) {
        return getOwnedUrl(id, userId).getShortUrl();
    }

    public void deleteUserUrl(String id, String userId) {
        ShortUrl existing = getOwnedUrl(id, userId);
        shortUrlRepository.delete(existing);
        urlCacheService.evict(existing.getShortUrl());
        clickCounterService.clearPendingClicks(existing.getShortUrl());
    }

    private ShortUrl getOwnedUrl(String id, String userId) {
        ShortUrl existing = shortUrlRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Short URL not found"));
        if (userId == null || !userId.equals(existing.getUserId())) {
            throw new ForbiddenException("You do not have permission to modify this link");
        }
        return existing;
    }

    private RedirectResolution checkRestrictions(ShortUrl entity) {
        if (isExpired(entity)) {
            return new RedirectResolution.Expired("This link has expired.");
        }
        if (isMaxClicksReached(entity)) {
            return new RedirectResolution.Expired("This link has reached its maximum click limit.");
        }
        if (entity.getPasswordHash() != null && !entity.getPasswordHash().isBlank()) {
            return new RedirectResolution.PasswordRequired(entity.getShortUrl());
        }
        return null;
    }

    private static boolean isExpired(ShortUrl entity) {
        return entity.getExpiresAt() != null && !Instant.now().isBefore(entity.getExpiresAt());
    }

    private boolean isMaxClicksReached(ShortUrl entity) {
        if (entity.getMaxClicks() == null) {
            return false;
        }
        long totalClicks = entity.getClicks() + clickCounterService.getPendingClicks(entity.getShortUrl());
        return totalClicks >= entity.getMaxClicks();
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

    private String buildFullShortUrl(String shortCode) {
        String base = appProperties.getBaseUrl();
        if (base == null || base.isBlank()) {
            return "/" + shortCode;
        }
        String normalizedBase = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        return normalizedBase + "/" + shortCode;
    }

    public sealed interface RedirectResolution {
        record Redirect(String destinationUrl, String ruleId, String variantName) implements RedirectResolution {
            public Redirect(String destinationUrl) {
                this(destinationUrl, null, SmartRoutingService.DEFAULT_VARIANT);
            }
        }

        record Expired(String reason) implements RedirectResolution {
        }

        record PasswordRequired(String shortCode) implements RedirectResolution {
        }

        record InvalidPassword(String shortCode) implements RedirectResolution {
        }
    }
}
