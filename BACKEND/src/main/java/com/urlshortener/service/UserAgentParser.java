package com.urlshortener.service;

import java.util.Locale;

/**
 * Classifies User-Agent strings into device type, browser, and operating system.
 */
public final class UserAgentParser {

    private UserAgentParser() {
    }

    public static ParsedUserAgent parse(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return new ParsedUserAgent("Unknown", "Other", "Other");
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        return new ParsedUserAgent(detectDevice(ua), detectBrowser(ua), detectOs(ua));
    }

    private static String detectDevice(String ua) {
        if (ua.contains("bot") || ua.contains("crawler") || ua.contains("spider") || ua.contains("curl")) {
            return "Bot";
        }
        if (ua.contains("ipad") || ua.contains("tablet")) {
            return "Tablet";
        }
        if (ua.contains("mobile") || ua.contains("iphone") || (ua.contains("android") && !ua.contains("tablet"))) {
            return "Mobile";
        }
        return "Desktop";
    }

    private static String detectBrowser(String ua) {
        if (ua.contains("edg/")) {
            return "Edge";
        }
        if (ua.contains("opr/") || ua.contains("opera")) {
            return "Opera";
        }
        if (ua.contains("chrome/") && !ua.contains("edg/") && !ua.contains("opr/")) {
            return "Chrome";
        }
        if (ua.contains("firefox/")) {
            return "Firefox";
        }
        if (ua.contains("safari/") && !ua.contains("chrome/")) {
            return "Safari";
        }
        return "Other";
    }

    private static String detectOs(String ua) {
        if (ua.contains("iphone") || ua.contains("ipad") || ua.contains("ipod")) {
            return "iOS";
        }
        if (ua.contains("android")) {
            return "Android";
        }
        if (ua.contains("windows")) {
            return "Windows";
        }
        if (ua.contains("mac os x") || ua.contains("macintosh")) {
            return "macOS";
        }
        if (ua.contains("linux")) {
            return "Linux";
        }
        return "Other";
    }

    public static String detectRoutingDevice(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "DESKTOP";
        }
        String os = detectOs(userAgent.toLowerCase(Locale.ROOT));
        if ("iOS".equalsIgnoreCase(os)) {
            return "IOS";
        }
        if ("Android".equalsIgnoreCase(os)) {
            return "ANDROID";
        }
        return "DESKTOP";
    }

    public record ParsedUserAgent(String deviceType, String browser, String os) {
    }
}
