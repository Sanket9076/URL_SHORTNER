package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import com.urlshortener.dto.RoutingRuleDto;
import com.urlshortener.exception.BadRequestException;
import com.urlshortener.model.RoutingRule;
import com.urlshortener.model.RoutingRule.RuleType;
import com.urlshortener.service.SmartRoutingService.RoutingDecision;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmartRoutingServiceTest {

    private static final String DEFAULT_URL = "https://default.example.com";
    private static final Instant FIXED_NOW = Instant.parse("2026-12-09T12:00:00Z");

    private SmartRoutingService createService(Random random) {
        AppProperties props = new AppProperties();
        UrlValidationService validationService = new UrlValidationService(props);
        return new SmartRoutingService(validationService, Clock.fixed(FIXED_NOW, ZoneOffset.UTC), random);
    }

    @Test
    void enforcesRulePrecedenceDeviceThenCountryThenTimeThenAbThenDefault() {
        SmartRoutingService service = createService(new Random(42));
        // Deliberately supply rules in reverse priority order.
        List<RoutingRule> rules = service.validateAndNormalize(List.of(
                new RoutingRuleDto("r-ab", "Variant B", RuleType.AB_SPLIT, "https://ab.example.com",
                        null, null, null, null, 100),
                new RoutingRuleDto("r-time", "Launch Window", RuleType.TIME_WINDOW, "https://time.example.com",
                        null, null, FIXED_NOW.minusSeconds(60), FIXED_NOW.plusSeconds(60), null),
                new RoutingRuleDto("r-country", "India Offer", RuleType.COUNTRY, "https://in.example.com",
                        null, "IN", null, null, null),
                new RoutingRuleDto("r-device", "iOS App", RuleType.DEVICE, "https://ios.example.com",
                        "IOS", null, null, null, null)
        ));

        // 1. iOS + IN + active window + AB -> DEVICE wins
        RoutingDecision deviceWin = service.resolve(
                DEFAULT_URL, rules, "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X)", "IN"
        );
        assertEquals("https://ios.example.com", deviceWin.destinationUrl());
        assertEquals("iOS App", deviceWin.variantName());

        // 2. Android + IN + active window + AB -> COUNTRY wins
        RoutingDecision countryWin = service.resolve(
                DEFAULT_URL, rules, "Mozilla/5.0 (Linux; Android 14)", "IN"
        );
        assertEquals("https://in.example.com", countryWin.destinationUrl());
        assertEquals("India Offer", countryWin.variantName());

        // 3. Android + US + active window + AB -> TIME_WINDOW wins
        RoutingDecision timeWin = service.resolve(
                DEFAULT_URL, rules, "Mozilla/5.0 (Linux; Android 14)", "US"
        );
        assertEquals("https://time.example.com", timeWin.destinationUrl());
        assertEquals("Launch Window", timeWin.variantName());

        // 4. Expired time window -> AB_SPLIT wins
        List<RoutingRule> expiredTimeRules = service.validateAndNormalize(List.of(
                new RoutingRuleDto("r-ab", "Variant B", RuleType.AB_SPLIT, "https://ab.example.com",
                        null, null, null, null, 100),
                new RoutingRuleDto("r-time", "Past Window", RuleType.TIME_WINDOW, "https://time.example.com",
                        null, null, FIXED_NOW.minusSeconds(120), FIXED_NOW.minusSeconds(10), null)
        ));
        RoutingDecision abWin = service.resolve(DEFAULT_URL, expiredTimeRules, "Mozilla/5.0", "US");
        assertEquals("https://ab.example.com", abWin.destinationUrl());
        assertEquals("Variant B", abWin.variantName());

        // 5. No matching rules -> Default URL
        RoutingDecision defaultWin = service.resolve(DEFAULT_URL, List.of(), "Mozilla/5.0", "US");
        assertEquals(DEFAULT_URL, defaultWin.destinationUrl());
        assertEquals("Default", defaultWin.variantName());
    }

    @Test
    void abSplitDistributesTrafficProportionallyByWeight() {
        SmartRoutingService service = createService(new Random(12345L));
        List<RoutingRule> rules = service.validateAndNormalize(List.of(
                new RoutingRuleDto("a", "Variant A", RuleType.AB_SPLIT, "https://a.example.com",
                        null, null, null, null, 70),
                new RoutingRuleDto("b", "Variant B", RuleType.AB_SPLIT, "https://b.example.com",
                        null, null, null, null, 30)
        ));

        int total = 10_000;
        int countA = 0;
        for (int i = 0; i < total; i++) {
            RoutingDecision decision = service.resolve(DEFAULT_URL, rules, "Mozilla/5.0", null);
            if ("Variant A".equals(decision.variantName())) {
                countA++;
            }
        }
        double ratioA = (double) countA / total;
        assertTrue(ratioA > 0.67 && ratioA < 0.73, "Expected ~0.70 for Variant A, got " + ratioA);
    }

    @Test
    void rejectsTooManyRulesAndUnsafeDestinationUrls() {
        SmartRoutingService service = createService(new Random(1));
        List<RoutingRuleDto> elevenRules = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            elevenRules.add(new RoutingRuleDto(null, "R" + i, RuleType.AB_SPLIT,
                    "https://example.com/" + i, null, null, null, null, 10));
        }
        assertThrows(BadRequestException.class, () -> service.validateAndNormalize(elevenRules));

        List<RoutingRuleDto> localhostRule = List.of(
                new RoutingRuleDto(null, "Bad", RuleType.DEVICE, "http://127.0.0.1/admin",
                        "DESKTOP", null, null, null, null)
        );
        assertThrows(BadRequestException.class, () -> service.validateAndNormalize(localhostRule));
    }
}
