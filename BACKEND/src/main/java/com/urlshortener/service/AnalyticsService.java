package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import com.urlshortener.dto.ClickMetadata;
import com.urlshortener.dto.UrlAnalyticsResponse;
import com.urlshortener.dto.UrlAnalyticsResponse.CategoryCount;
import com.urlshortener.dto.UrlAnalyticsResponse.DailyClickCount;
import com.urlshortener.exception.ForbiddenException;
import com.urlshortener.exception.ResourceNotFoundException;
import com.urlshortener.model.ClickEvent;
import com.urlshortener.model.ShortUrl;
import com.urlshortener.repository.ClickEventRepository;
import com.urlshortener.repository.ShortUrlRepository;
import com.urlshortener.service.UserAgentParser.ParsedUserAgent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Persists anonymized {@link ClickEvent} records asynchronously and aggregates link analytics.
 */
@Service
public class AnalyticsService {

    private static final DateTimeFormatter DAY_FORMATTER =
            DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC);

    private final ClickEventRepository clickEventRepository;
    private final ShortUrlRepository shortUrlRepository;
    private final AppProperties appProperties;

    public AnalyticsService(
            ClickEventRepository clickEventRepository,
            ShortUrlRepository shortUrlRepository,
            AppProperties appProperties
    ) {
        this.clickEventRepository = clickEventRepository;
        this.shortUrlRepository = shortUrlRepository;
        this.appProperties = appProperties;
    }

    @Async("clickTaskExecutor")
    public void recordClickEvent(String shortCode, ClickMetadata metadata) {
        ParsedUserAgent parsed = UserAgentParser.parse(metadata.userAgent());
        String referrer = normalizeReferrer(metadata.referrer());
        String country = normalizeCountry(metadata.country());
        String ipHash = hashIp(metadata.clientIp(), appProperties.getAnalyticsSalt());
        String urlId = shortUrlRepository.findByShortUrl(shortCode)
                .map(ShortUrl::getId)
                .orElse(null);

        ClickEvent event = new ClickEvent(
                urlId,
                shortCode,
                Instant.now(),
                referrer,
                country,
                parsed.deviceType(),
                parsed.browser(),
                parsed.os(),
                ipHash
        );
        event.setRuleId(metadata.ruleId());
        event.setVariantName(metadata.variantName() != null && !metadata.variantName().isBlank()
                ? metadata.variantName()
                : SmartRoutingService.DEFAULT_VARIANT);
        clickEventRepository.save(event);
    }

    public UrlAnalyticsResponse getUrlAnalytics(
            String urlId,
            String userId,
            Instant from,
            Instant to,
            Integer days
    ) {
        ShortUrl shortUrl = shortUrlRepository.findById(urlId)
                .orElseThrow(() -> new ResourceNotFoundException("Short URL not found"));
        if (userId == null || !userId.equals(shortUrl.getUserId())) {
            throw new ForbiddenException("You do not have permission to view analytics for this link");
        }

        Instant end = (to != null) ? to : Instant.now();
        int lookbackDays = (days != null && days > 0) ? Math.min(days, 365) : 30;
        Instant start = (from != null) ? from : end.minus(lookbackDays, ChronoUnit.DAYS);

        List<ClickEvent> events = clickEventRepository
                .findByShortCodeAndTimestampBetweenOrderByTimestampAsc(shortUrl.getShortUrl(), start, end);

        List<DailyClickCount> clicksOverTime = aggregateDaily(events);
        List<CategoryCount> topReferrers = aggregateCategory(events, ClickEvent::getReferrer, 10);
        List<CategoryCount> countries = aggregateCategory(events, ClickEvent::getCountry, 10);
        List<CategoryCount> devices = aggregateCategory(events, ClickEvent::getDeviceType, 10);
        List<CategoryCount> browsers = aggregateCategory(events, ClickEvent::getBrowser, 10);
        List<CategoryCount> operatingSystems = aggregateCategory(events, ClickEvent::getOs, 10);
        List<CategoryCount> variants = aggregateCategory(
                events,
                event -> (event.getVariantName() == null || event.getVariantName().isBlank())
                        ? SmartRoutingService.DEFAULT_VARIANT
                        : event.getVariantName(),
                20
        );

        return new UrlAnalyticsResponse(
                shortUrl.getId(),
                shortUrl.getShortUrl(),
                shortUrl.getFullUrl(),
                events.size(),
                clicksOverTime,
                topReferrers,
                countries,
                devices,
                browsers,
                operatingSystems,
                variants
        );
    }

    static String hashIp(String ip, String salt) {
        String raw = (ip == null || ip.isBlank()) ? "unknown" : ip.trim();
        String safeSalt = (salt == null) ? "" : salt;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest((safeSalt + ":" + raw).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static List<DailyClickCount> aggregateDaily(List<ClickEvent> events) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (ClickEvent event : events) {
            if (event.getTimestamp() != null) {
                String day = DAY_FORMATTER.format(event.getTimestamp());
                counts.merge(day, 1L, Long::sum);
            }
        }
        return counts.entrySet().stream()
                .map(entry -> new DailyClickCount(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static List<CategoryCount> aggregateCategory(
            List<ClickEvent> events,
            Function<ClickEvent, String> extractor,
            int limit
    ) {
        Map<String, Long> counts = events.stream()
                .map(extractor)
                .map(val -> (val == null || val.isBlank()) ? "Unknown" : val)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(limit)
                .map(entry -> new CategoryCount(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static String normalizeReferrer(String rawReferrer) {
        if (rawReferrer == null || rawReferrer.isBlank()) {
            return "Direct";
        }
        try {
            String host = URI.create(rawReferrer.trim()).getHost();
            return (host != null && !host.isBlank()) ? host : "Direct";
        } catch (IllegalArgumentException ex) {
            return "Direct";
        }
    }

    private static String normalizeCountry(String rawCountry) {
        if (rawCountry == null || rawCountry.isBlank() || "XX".equalsIgnoreCase(rawCountry)) {
            return "Unknown";
        }
        return rawCountry.trim().toUpperCase();
    }
}
