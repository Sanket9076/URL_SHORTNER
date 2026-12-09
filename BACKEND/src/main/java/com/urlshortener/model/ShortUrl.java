package com.urlshortener.model;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * MongoDB document representing a shortened URL mapping, click counter, and access controls.
 */
@Document(collection = "short_urls")
public class ShortUrl {

    @Id
    private String id;

    @Field("full_url")
    private String fullUrl;

    @Field("short_url")
    @Indexed(unique = true)
    private String shortUrl;

    private long clicks = 0L;

    @Field("user_id")
    @Indexed
    private String userId;

    @Field("expires_at")
    private Instant expiresAt;

    @Field("max_clicks")
    private Long maxClicks;

    @Field("password_hash")
    private String passwordHash;

    @Field("routing_rules")
    private List<RoutingRule> routingRules = new ArrayList<>();

    @CreatedDate
    private Instant createdAt;

    public ShortUrl() {
    }

    public ShortUrl(String fullUrl, String shortUrl, String userId) {
        this.fullUrl = fullUrl;
        this.shortUrl = shortUrl;
        this.userId = userId;
        this.clicks = 0L;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getFullUrl() {
        return fullUrl;
    }

    public void setFullUrl(String fullUrl) {
        this.fullUrl = fullUrl;
    }

    public String getShortUrl() {
        return shortUrl;
    }

    public void setShortUrl(String shortUrl) {
        this.shortUrl = shortUrl;
    }

    public long getClicks() {
        return clicks;
    }

    public void setClicks(long clicks) {
        this.clicks = clicks;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Long getMaxClicks() {
        return maxClicks;
    }

    public void setMaxClicks(Long maxClicks) {
        this.maxClicks = maxClicks;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public List<RoutingRule> getRoutingRules() {
        return routingRules;
    }

    public void setRoutingRules(List<RoutingRule> routingRules) {
        this.routingRules = routingRules != null ? new ArrayList<>(routingRules) : new ArrayList<>();
    }

    public boolean hasRoutingRules() {
        return routingRules != null && !routingRules.isEmpty();
    }

    public boolean hasRestrictions() {
        return expiresAt != null || maxClicks != null || (passwordHash != null && !passwordHash.isBlank());
    }
}
