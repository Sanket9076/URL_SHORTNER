package com.urlshortener.security;

import com.urlshortener.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * Resolves the client IP address without blindly trusting spoofable {@code X-Forwarded-For}
 * headers. Only the right-most {@code trustedProxyCount} proxy hops are stripped.
 */
@Component
public class ClientIpResolver {

    private final AppProperties appProperties;

    public ClientIpResolver(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public String resolve(HttpServletRequest request) {
        int trustedProxies = Math.max(0, appProperties.getTrustedProxyCount());
        String remoteAddr = request.getRemoteAddr();
        if (trustedProxies == 0) {
            return remoteAddr != null ? remoteAddr : "unknown";
        }

        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor == null || forwardedFor.isBlank()) {
            return remoteAddr != null ? remoteAddr : "unknown";
        }

        String[] parts = forwardedFor.split(",");
        int index = Math.max(0, parts.length - trustedProxies);
        String candidate = parts[index].trim();
        return candidate.isEmpty() ? (remoteAddr != null ? remoteAddr : "unknown") : candidate;
    }
}
