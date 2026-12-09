package com.urlshortener.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed application configuration bound from the {@code app} prefix.
 */
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String baseUrl = "http://localhost:8080";
    private String frontendUrl = "";
    private String corsAllowedOrigins = "http://localhost:5173,http://localhost:5174,http://localhost:5175";
    private String jwtSecret;
    private long jwtExpirationMs = 3_600_000L;
    private boolean cookieSecure = false;
    private String cookieSameSite = "Lax";
    private long cacheTtlSeconds = 3600L;
    private long clickFlushIntervalMs = 10_000L;
    private long clickEventRetentionDays = 90L;
    private int urlMaxLength = 2048;
    private int trustedProxyCount = 0;
    private String analyticsSalt = "dev-analytics-salt-change-in-prod";
    private String metricsToken = "";
    private RateLimit rateLimit = new RateLimit();
    private SafeBrowsing safeBrowsing = new SafeBrowsing();

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getFrontendUrl() {
        return frontendUrl;
    }

    public void setFrontendUrl(String frontendUrl) {
        this.frontendUrl = frontendUrl;
    }

    public String getCorsAllowedOrigins() {
        return corsAllowedOrigins;
    }

    public void setCorsAllowedOrigins(String corsAllowedOrigins) {
        this.corsAllowedOrigins = corsAllowedOrigins;
    }

    public String getJwtSecret() {
        return jwtSecret;
    }

    public void setJwtSecret(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    public long getJwtExpirationMs() {
        return jwtExpirationMs;
    }

    public void setJwtExpirationMs(long jwtExpirationMs) {
        this.jwtExpirationMs = jwtExpirationMs;
    }

    public boolean isCookieSecure() {
        return cookieSecure;
    }

    public void setCookieSecure(boolean cookieSecure) {
        this.cookieSecure = cookieSecure;
    }

    public String getCookieSameSite() {
        return cookieSameSite;
    }

    public void setCookieSameSite(String cookieSameSite) {
        this.cookieSameSite = cookieSameSite;
    }

    public long getCacheTtlSeconds() {
        return cacheTtlSeconds;
    }

    public void setCacheTtlSeconds(long cacheTtlSeconds) {
        this.cacheTtlSeconds = cacheTtlSeconds;
    }

    public long getClickFlushIntervalMs() {
        return clickFlushIntervalMs;
    }

    public void setClickFlushIntervalMs(long clickFlushIntervalMs) {
        this.clickFlushIntervalMs = clickFlushIntervalMs;
    }

    public long getClickEventRetentionDays() {
        return clickEventRetentionDays;
    }

    public void setClickEventRetentionDays(long clickEventRetentionDays) {
        this.clickEventRetentionDays = clickEventRetentionDays;
    }

    public int getUrlMaxLength() {
        return urlMaxLength;
    }

    public void setUrlMaxLength(int urlMaxLength) {
        this.urlMaxLength = urlMaxLength;
    }

    public int getTrustedProxyCount() {
        return trustedProxyCount;
    }

    public void setTrustedProxyCount(int trustedProxyCount) {
        this.trustedProxyCount = trustedProxyCount;
    }

    public String getAnalyticsSalt() {
        return analyticsSalt;
    }

    public void setAnalyticsSalt(String analyticsSalt) {
        this.analyticsSalt = analyticsSalt;
    }

    public String getMetricsToken() {
        return metricsToken;
    }

    public void setMetricsToken(String metricsToken) {
        this.metricsToken = metricsToken;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public void setRateLimit(RateLimit rateLimit) {
        this.rateLimit = rateLimit;
    }

    public SafeBrowsing getSafeBrowsing() {
        return safeBrowsing;
    }

    public void setSafeBrowsing(SafeBrowsing safeBrowsing) {
        this.safeBrowsing = safeBrowsing;
    }

    public static class RateLimit {
        private boolean enabled = true;
        private long createCapacity = 20L;
        private long createWindowSeconds = 60L;
        private long authCapacity = 10L;
        private long authWindowSeconds = 60L;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public long getCreateCapacity() {
            return createCapacity;
        }

        public void setCreateCapacity(long createCapacity) {
            this.createCapacity = createCapacity;
        }

        public long getCreateWindowSeconds() {
            return createWindowSeconds;
        }

        public void setCreateWindowSeconds(long createWindowSeconds) {
            this.createWindowSeconds = createWindowSeconds;
        }

        public long getAuthCapacity() {
            return authCapacity;
        }

        public void setAuthCapacity(long authCapacity) {
            this.authCapacity = authCapacity;
        }

        public long getAuthWindowSeconds() {
            return authWindowSeconds;
        }

        public void setAuthWindowSeconds(long authWindowSeconds) {
            this.authWindowSeconds = authWindowSeconds;
        }
    }

    public static class SafeBrowsing {
        private boolean enabled = false;
        private String apiKey = "";
        private String endpoint = "https://safebrowsing.googleapis.com/v4/threatMatches:find";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getEndpoint() {
            return endpoint;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }
    }
}
