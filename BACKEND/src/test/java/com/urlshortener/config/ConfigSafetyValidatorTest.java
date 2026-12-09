package com.urlshortener.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigSafetyValidatorTest {

    @Test
    void nonProdProfileAllowsDevDefaults() {
        MockEnvironment env = new MockEnvironment();
        AppProperties props = new AppProperties();
        props.setJwtSecret(ConfigSafetyValidator.DEV_JWT_SECRET);
        props.setAnalyticsSalt(ConfigSafetyValidator.DEV_ANALYTICS_SALT);

        ConfigSafetyValidator validator = new ConfigSafetyValidator(env, props);
        assertDoesNotThrow(validator::validate);
    }

    @Test
    void prodProfileRejectsDevJwtSecretAndAnalyticsSalt() {
        MockEnvironment env = new MockEnvironment().withProperty("spring.profiles.active", "prod");
        env.setActiveProfiles("prod");
        AppProperties props = new AppProperties();
        props.setJwtSecret(ConfigSafetyValidator.DEV_JWT_SECRET);
        props.setAnalyticsSalt(ConfigSafetyValidator.DEV_ANALYTICS_SALT);
        props.setCookieSecure(true);
        props.setCookieSameSite("None");

        ConfigSafetyValidator validator = new ConfigSafetyValidator(env, props);
        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::validate);
        assertTrue(ex.getMessage().contains("JWT_SECRET"));
        assertTrue(ex.getMessage().contains("ANALYTICS_SALT"));
    }

    @Test
    void prodProfileRejectsShortOrPlaceholderSecrets() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        AppProperties props = new AppProperties();
        props.setJwtSecret("too-short-secret");
        props.setAnalyticsSalt("replace-with-random-analytics-salt");
        props.setCookieSecure(true);
        props.setCookieSameSite("None");

        ConfigSafetyValidator validator = new ConfigSafetyValidator(env, props);
        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::validate);
        assertTrue(ex.getMessage().contains("JWT_SECRET"));
        assertTrue(ex.getMessage().contains("ANALYTICS_SALT"));
    }

    @Test
    void prodProfileRejectsSameSiteNoneWithoutSecureTrue() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        AppProperties props = new AppProperties();
        props.setJwtSecret("prod-9f8e7d6c5b4a39281726354453627180-random-key");
        props.setAnalyticsSalt("prod-9a8b7c6d5e4f3a2b1c");
        props.setCookieSecure(false);
        props.setCookieSameSite("None");

        ConfigSafetyValidator validator = new ConfigSafetyValidator(env, props);
        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::validate);
        assertTrue(ex.getMessage().contains("COOKIE_SECURE=true"));
    }

    @Test
    void prodProfileAcceptsStrongSecretsAndCrossSiteCookieFlags() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        AppProperties props = new AppProperties();
        props.setJwtSecret("a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f6");
        props.setAnalyticsSalt("salt-9876543210abcdef");
        props.setCookieSecure(true);
        props.setCookieSameSite("None");

        ConfigSafetyValidator validator = new ConfigSafetyValidator(env, props);
        assertDoesNotThrow(validator::validate);
    }
}
