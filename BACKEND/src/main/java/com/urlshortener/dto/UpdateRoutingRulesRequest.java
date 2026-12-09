package com.urlshortener.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Request body for replacing the smart routing rules on a shortened URL.
 */
public record UpdateRoutingRulesRequest(
        @NotNull(message = "Rules list is required")
        @Valid
        List<RoutingRuleDto> rules
) {
}
