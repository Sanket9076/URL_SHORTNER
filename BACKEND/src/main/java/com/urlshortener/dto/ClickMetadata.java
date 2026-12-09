package com.urlshortener.dto;

/**
 * Request metadata captured at redirect time before asynchronous persistence.
 */
public record ClickMetadata(
        String referrer,
        String country,
        String userAgent,
        String clientIp,
        String ruleId,
        String variantName
) {
    public ClickMetadata(String referrer, String country, String userAgent, String clientIp) {
        this(referrer, country, userAgent, clientIp, null, null);
    }
}
