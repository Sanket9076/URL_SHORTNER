package com.urlshortener.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.urlshortener.config.AppProperties;
import com.urlshortener.dto.ErrorResponse;
import com.urlshortener.security.RateLimitService.RateLimitDecision;
import com.urlshortener.service.UrlMetrics;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Applies per-IP and per-user rate limits to URL creation and authentication endpoints.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitService rateLimitService;
    private final ClientIpResolver clientIpResolver;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final UrlMetrics urlMetrics;

    public RateLimitFilter(
            RateLimitService rateLimitService,
            ClientIpResolver clientIpResolver,
            AppProperties appProperties,
            ObjectMapper objectMapper
    ) {
        this(rateLimitService, clientIpResolver, appProperties, objectMapper, new UrlMetrics());
    }

    @Autowired
    public RateLimitFilter(
            RateLimitService rateLimitService,
            ClientIpResolver clientIpResolver,
            AppProperties appProperties,
            ObjectMapper objectMapper,
            ObjectProvider<UrlMetrics> urlMetricsProvider
    ) {
        this(
                rateLimitService,
                clientIpResolver,
                appProperties,
                objectMapper,
                urlMetricsProvider.getIfAvailable(UrlMetrics::new)
        );
    }

    private RateLimitFilter(
            RateLimitService rateLimitService,
            ClientIpResolver clientIpResolver,
            AppProperties appProperties,
            ObjectMapper objectMapper,
            UrlMetrics urlMetrics
    ) {
        this.rateLimitService = rateLimitService;
        this.clientIpResolver = clientIpResolver;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        this.urlMetrics = urlMetrics;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!appProperties.getRateLimit().isEnabled()
                || !HttpMethod.POST.matches(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        String clientIp = clientIpResolver.resolve(request);

        if ("/api/create".equals(path)) {
            long capacity = appProperties.getRateLimit().getCreateCapacity();
            long window = appProperties.getRateLimit().getCreateWindowSeconds();

            RateLimitDecision ipDecision = rateLimitService.tryConsume("create:ip:" + clientIp, capacity, window);
            if (!ipDecision.allowed()) {
                rejectTooManyRequests(response, path, ipDecision.retryAfterSeconds());
                return;
            }

            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
                RateLimitDecision userDecision =
                        rateLimitService.tryConsume("create:user:" + principal.id(), capacity, window);
                if (!userDecision.allowed()) {
                    rejectTooManyRequests(response, path, userDecision.retryAfterSeconds());
                    return;
                }
            }
        } else if ("/api/auth/login".equals(path) || "/api/auth/register".equals(path)) {
            long capacity = appProperties.getRateLimit().getAuthCapacity();
            long window = appProperties.getRateLimit().getAuthWindowSeconds();

            RateLimitDecision decision =
                    rateLimitService.tryConsume("auth:ip:" + clientIp + ":" + path, capacity, window);
            if (!decision.allowed()) {
                rejectTooManyRequests(response, path, decision.retryAfterSeconds());
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private void rejectTooManyRequests(
            HttpServletResponse response,
            String endpoint,
            long retryAfterSeconds
    ) throws IOException {
        urlMetrics.recordRateLimit429(endpoint);
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1L, retryAfterSeconds)));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(
                response.getWriter(),
                new ErrorResponse(false, "Too many requests. Please try again later.")
        );
    }
}
