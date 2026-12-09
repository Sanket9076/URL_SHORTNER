package com.urlshortener.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Fails fast on startup when the {@code prod} profile is active and critical
 * secrets or cross-site cookie flags are misconfigured.
 */
@Component
public class ConfigSafetyValidator implements InitializingBean {

    public static final String DEV_JWT_SECRET =
            "dev-only-change-this-secret-key-at-least-32-bytes-long";
    public static final String DEV_ANALYTICS_SALT =
            "dev-analytics-salt-change-in-prod";

    private static final Set<String> PLACEHOLDER_SECRETS = Set.of(
            DEV_JWT_SECRET,
            "replace-with-a-strong-random-secret-key-at-least-32-chars",
            DEV_ANALYTICS_SALT,
            "replace-with-random-analytics-salt"
    );

    private static final Set<String> VALID_SAME_SITE_VALUES = Set.of("strict", "lax", "none");

    private final Environment environment;
    private final AppProperties appProperties;

    public ConfigSafetyValidator(Environment environment, AppProperties appProperties) {
        this.environment = environment;
        this.appProperties = appProperties;
    }

    @Override
    public void afterPropertiesSet() {
        validate();
    }

    public void validate() {
        if (!environment.acceptsProfiles(Profiles.of("prod"))) {
            return;
        }

        List<String> errors = new ArrayList<>();

        String jwtSecret = appProperties.getJwtSecret();
        if (isWeakOrDefaultSecret(jwtSecret, 32)) {
            errors.add("JWT_SECRET must be set to a non-default random secret of at least 32 bytes in prod");
        }

        String analyticsSalt = appProperties.getAnalyticsSalt();
        if (isWeakOrDefaultSecret(analyticsSalt, 16)) {
            errors.add("ANALYTICS_SALT must be set to a non-default random secret of at least 16 bytes in prod");
        }

        String sameSite = appProperties.getCookieSameSite();
        if (sameSite != null && !sameSite.isBlank()) {
            String normalized = sameSite.trim().toLowerCase(Locale.ROOT);
            if (!VALID_SAME_SITE_VALUES.contains(normalized)) {
                errors.add("COOKIE_SAME_SITE must be one of Strict, Lax, or None");
            } else if ("none".equals(normalized) && !appProperties.isCookieSecure()) {
                errors.add("COOKIE_SAME_SITE=None requires COOKIE_SECURE=true in prod");
            }
        }

        if (!errors.isEmpty()) {
            throw new IllegalStateException(
                    "Invalid production configuration: " + String.join("; ", errors));
        }
    }

    private static boolean isWeakOrDefaultSecret(String value, int minBytes) {
        if (value == null || value.isBlank()) {
            return true;
        }
        String trimmed = value.trim();
        if (PLACEHOLDER_SECRETS.contains(trimmed)) {
            return true;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("dev-") || lower.startsWith("replace-with-")) {
            return true;
        }
        return trimmed.getBytes(StandardCharsets.UTF_8).length < minBytes;
    }
}
