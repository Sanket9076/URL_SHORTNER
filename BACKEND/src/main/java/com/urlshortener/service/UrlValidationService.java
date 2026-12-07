package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import com.urlshortener.exception.BadRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Validates destination URLs against scheme allowlists, length limits, private/loopback IPs,
 * and an optional Google Safe Browsing API check.
 */
@Service
public class UrlValidationService {

    private static final Logger log = LoggerFactory.getLogger(UrlValidationService.class);

    private final AppProperties appProperties;
    private final RestClient restClient;

    @Autowired
    public UrlValidationService(AppProperties appProperties) {
        this(appProperties, buildDefaultRestClient());
    }

    UrlValidationService(AppProperties appProperties, RestClient restClient) {
        this.appProperties = appProperties;
        this.restClient = restClient;
    }

    public String validateAndNormalize(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new BadRequestException("URL is required");
        }

        String trimmed = rawUrl.trim();
        int maxLength = Math.max(32, appProperties.getUrlMaxLength());
        if (trimmed.length() > maxLength) {
            throw new BadRequestException("URL exceeds maximum length of " + maxLength + " characters");
        }

        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException ex) {
            throw new BadRequestException("Please provide a valid http:// or https:// URL");
        }

        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null
                || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
                || host == null
                || host.isBlank()) {
            throw new BadRequestException("Please provide a valid http:// or https:// URL");
        }

        validateHostNotInternal(host);
        checkSafeBrowsingIfEnabled(trimmed);
        return trimmed;
    }

    private void validateHostNotInternal(String rawHost) {
        String host = rawHost.toLowerCase(Locale.ROOT);
        if (host.startsWith("[") && host.endsWith("]")) {
            host = host.substring(1, host.length() - 1);
        }

        if ("localhost".equals(host)
                || host.endsWith(".localhost")
                || host.endsWith(".local")
                || host.endsWith(".internal")
                || host.endsWith(".localdomain")) {
            throw new BadRequestException("Localhost and internal network URLs are not allowed");
        }

        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            for (InetAddress addr : addresses) {
                if (isDisallowedAddress(addr)) {
                    throw new BadRequestException("Private or loopback IP addresses are not allowed");
                }
            }
        } catch (UnknownHostException ex) {
            // Allow external domain names when DNS is unavailable in offline/test environments,
            // as long as the host did not match any blocked local pattern above.
            log.debug("DNS resolution skipped/failed for host {}: {}", host, ex.getMessage());
        }
    }

    private static boolean isDisallowedAddress(InetAddress addr) {
        if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress()) {
            return true;
        }
        if (addr instanceof Inet4Address ipv4) {
            byte[] bytes = ipv4.getAddress();
            int first = bytes[0] & 0xFF;
            int second = bytes[1] & 0xFF;
            // Block CGNAT 100.64.0.0/10 and "this network" 0.0.0.0/8
            if (first == 0 || (first == 100 && second >= 64 && second <= 127)) {
                return true;
            }
        }
        return false;
    }

    private void checkSafeBrowsingIfEnabled(String url) {
        AppProperties.SafeBrowsing config = appProperties.getSafeBrowsing();
        if (!config.isEnabled() || config.getApiKey() == null || config.getApiKey().isBlank()) {
            return;
        }

        Map<String, Object> body = Map.of(
                "client", Map.of("clientId", "url-shortener", "clientVersion", "1.0.0"),
                "threatInfo", Map.of(
                        "threatTypes", List.of(
                                "MALWARE",
                                "SOCIAL_ENGINEERING",
                                "UNWANTED_SOFTWARE",
                                "POTENTIALLY_HARMFUL_APPLICATION"
                        ),
                        "platformTypes", List.of("ANY_PLATFORM"),
                        "threatEntryTypes", List.of("URL"),
                        "threatEntries", List.of(Map.of("url", url))
                )
        );

        SafeBrowsingResponse response;
        try {
            response = restClient.post()
                    .uri(config.getEndpoint() + "?key={key}", config.getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(SafeBrowsingResponse.class);
        } catch (Exception ex) {
            log.warn("Google Safe Browsing check failed, allowing URL {}: {}", url, ex.getMessage());
            return;
        }

        if (response != null && response.matches() != null && !response.matches().isEmpty()) {
            throw new BadRequestException("URL was flagged as unsafe by Google Safe Browsing");
        }
    }

    private static RestClient buildDefaultRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(3000);
        return RestClient.builder().requestFactory(factory).build();
    }

    record SafeBrowsingResponse(List<Map<String, Object>> matches) {
    }
}
