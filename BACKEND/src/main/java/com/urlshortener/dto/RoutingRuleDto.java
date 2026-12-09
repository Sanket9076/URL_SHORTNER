package com.urlshortener.dto;

import com.urlshortener.model.RoutingRule;
import com.urlshortener.model.RoutingRule.RuleType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/**
 * API representation of a single smart-link routing rule.
 */
public record RoutingRuleDto(
        String id,
        String name,
        @NotNull(message = "Rule type is required") RuleType type,
        @NotBlank(message = "Destination URL is required") String destinationUrl,
        String deviceType,
        String countryCode,
        Instant startAt,
        Instant endAt,
        Integer weight
) {
    public static RoutingRuleDto from(RoutingRule rule) {
        return new RoutingRuleDto(
                rule.getId(),
                rule.getName(),
                rule.getType(),
                rule.getDestinationUrl(),
                rule.getDeviceType(),
                rule.getCountryCode(),
                rule.getStartAt(),
                rule.getEndAt(),
                rule.getWeight()
        );
    }
}
