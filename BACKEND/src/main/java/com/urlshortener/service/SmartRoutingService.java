package com.urlshortener.service;

import com.urlshortener.dto.RoutingRuleDto;
import com.urlshortener.exception.BadRequestException;
import com.urlshortener.model.RoutingRule;
import com.urlshortener.model.RoutingRule.RuleType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Validates smart-link routing rules and evaluates them in priority order:
 * DEVICE -> COUNTRY -> TIME_WINDOW -> AB_SPLIT -> Default URL.
 */
@Service
public class SmartRoutingService {

    public static final int MAX_RULES_PER_LINK = 10;
    public static final String DEFAULT_VARIANT = "Default";

    private static final Set<String> ALLOWED_DEVICES = Set.of("IOS", "ANDROID", "DESKTOP");
    private static final Pattern COUNTRY_PATTERN = Pattern.compile("^[A-Za-z]{2,3}$");

    private final UrlValidationService urlValidationService;
    private final Clock clock;
    private final Random random;

    @Autowired
    public SmartRoutingService(UrlValidationService urlValidationService) {
        this(urlValidationService, Clock.systemUTC(), new SecureRandom());
    }

    SmartRoutingService(UrlValidationService urlValidationService, Clock clock, Random random) {
        this.urlValidationService = urlValidationService;
        this.clock = clock;
        this.random = random;
    }

    public List<RoutingRule> validateAndNormalize(List<RoutingRuleDto> rawRules) {
        if (rawRules == null || rawRules.isEmpty()) {
            return List.of();
        }
        if (rawRules.size() > MAX_RULES_PER_LINK) {
            throw new BadRequestException("At most " + MAX_RULES_PER_LINK + " routing rules are allowed per link");
        }

        List<RoutingRule> normalized = new ArrayList<>(rawRules.size());
        for (int i = 0; i < rawRules.size(); i++) {
            RoutingRuleDto dto = rawRules.get(i);
            if (dto == null || dto.type() == null) {
                throw new BadRequestException("Each routing rule must specify a valid type");
            }
            String validDestination = urlValidationService.validateAndNormalize(dto.destinationUrl());

            RoutingRule rule = new RoutingRule();
            rule.setId(dto.id() != null && !dto.id().isBlank()
                    ? dto.id().trim()
                    : UUID.randomUUID().toString().substring(0, 8));
            rule.setType(dto.type());
            rule.setDestinationUrl(validDestination);

            switch (dto.type()) {
                case DEVICE -> {
                    String device = dto.deviceType() == null ? "" : dto.deviceType().trim().toUpperCase(Locale.ROOT);
                    if (!ALLOWED_DEVICES.contains(device)) {
                        throw new BadRequestException("DEVICE rule requires deviceType to be IOS, ANDROID, or DESKTOP");
                    }
                    rule.setDeviceType(device);
                    rule.setName(hasText(dto.name()) ? dto.name().trim() : "Device: " + device);
                }
                case COUNTRY -> {
                    String country = dto.countryCode() == null ? "" : dto.countryCode().trim().toUpperCase(Locale.ROOT);
                    if (!COUNTRY_PATTERN.matcher(country).matches()) {
                        throw new BadRequestException("COUNTRY rule requires a 2-3 letter ISO country code");
                    }
                    rule.setCountryCode(country);
                    rule.setName(hasText(dto.name()) ? dto.name().trim() : "Country: " + country);
                }
                case TIME_WINDOW -> {
                    if (dto.startAt() == null && dto.endAt() == null) {
                        throw new BadRequestException("TIME_WINDOW rule requires startAt and/or endAt");
                    }
                    if (dto.startAt() != null && dto.endAt() != null && !dto.startAt().isBefore(dto.endAt())) {
                        throw new BadRequestException("TIME_WINDOW rule startAt must be before endAt");
                    }
                    rule.setStartAt(dto.startAt());
                    rule.setEndAt(dto.endAt());
                    rule.setName(hasText(dto.name()) ? dto.name().trim() : "Time Window #" + (i + 1));
                }
                case AB_SPLIT -> {
                    Integer weight = dto.weight();
                    if (weight == null || weight < 1 || weight > 1000) {
                        throw new BadRequestException("AB_SPLIT rule requires weight between 1 and 1000");
                    }
                    rule.setWeight(weight);
                    rule.setName(hasText(dto.name()) ? dto.name().trim() : "Variant " + (i + 1));
                }
            }
            normalized.add(rule);
        }
        return normalized;
    }

    public RoutingDecision resolve(
            String defaultUrl,
            List<RoutingRule> rules,
            String userAgent,
            String countryHeader
    ) {
        if (rules == null || rules.isEmpty()) {
            return new RoutingDecision(defaultUrl, null, DEFAULT_VARIANT);
        }

        // 1. DEVICE rules
        String detectedDevice = UserAgentParser.detectRoutingDevice(userAgent);
        for (RoutingRule rule : rules) {
            if (rule.getType() == RuleType.DEVICE
                    && detectedDevice.equalsIgnoreCase(rule.getDeviceType())) {
                return toDecision(rule);
            }
        }

        // 2. COUNTRY rules
        String normalizedCountry = countryHeader == null ? null : countryHeader.trim().toUpperCase(Locale.ROOT);
        if (normalizedCountry != null && !normalizedCountry.isBlank()) {
            for (RoutingRule rule : rules) {
                if (rule.getType() == RuleType.COUNTRY
                        && normalizedCountry.equalsIgnoreCase(rule.getCountryCode())) {
                    return toDecision(rule);
                }
            }
        }

        // 3. TIME_WINDOW rules
        Instant now = clock.instant();
        for (RoutingRule rule : rules) {
            if (rule.getType() == RuleType.TIME_WINDOW && isWithinWindow(rule, now)) {
                return toDecision(rule);
            }
        }

        // 4. AB_SPLIT rules (weighted random selection)
        List<RoutingRule> abRules = rules.stream()
                .filter(rule -> rule.getType() == RuleType.AB_SPLIT && rule.getWeight() != null && rule.getWeight() > 0)
                .toList();
        if (!abRules.isEmpty()) {
            int totalWeight = abRules.stream().mapToInt(RoutingRule::getWeight).sum();
            int roll = random.nextInt(totalWeight);
            int cumulative = 0;
            for (RoutingRule rule : abRules) {
                cumulative += rule.getWeight();
                if (roll < cumulative) {
                    return toDecision(rule);
                }
            }
            return toDecision(abRules.get(abRules.size() - 1));
        }

        // 5. Fallback to default link destination
        return new RoutingDecision(defaultUrl, null, DEFAULT_VARIANT);
    }

    private static boolean isWithinWindow(RoutingRule rule, Instant now) {
        Instant start = rule.getStartAt();
        Instant end = rule.getEndAt();
        if (start != null && now.isBefore(start)) {
            return false;
        }
        if (end != null && !now.isBefore(end)) {
            return false;
        }
        return true;
    }

    private static RoutingDecision toDecision(RoutingRule rule) {
        String label = hasText(rule.getName()) ? rule.getName() : rule.getType().name();
        return new RoutingDecision(rule.getDestinationUrl(), rule.getId(), label);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public record RoutingDecision(String destinationUrl, String ruleId, String variantName) {
    }
}
