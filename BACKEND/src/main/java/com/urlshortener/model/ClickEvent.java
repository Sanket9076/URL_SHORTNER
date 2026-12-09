package com.urlshortener.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;

/**
 * MongoDB document capturing anonymized metadata for a single short-link redirect.
 */
@Document(collection = "click_events")
@CompoundIndex(name = "short_code_ts_idx", def = "{'short_code': 1, 'timestamp': -1}")
public class ClickEvent {

    @Id
    private String id;

    @Field("url_id")
    @Indexed
    private String urlId;

    @Field("short_code")
    @Indexed
    private String shortCode;

    @Indexed
    private Instant timestamp;

    private String referrer;

    private String country;

    @Field("device_type")
    private String deviceType;

    private String browser;

    private String os;

    @Field("ip_hash")
    private String ipHash;

    @Field("rule_id")
    private String ruleId;

    @Field("variant_name")
    private String variantName;

    public ClickEvent() {
    }

    public ClickEvent(
            String urlId,
            String shortCode,
            Instant timestamp,
            String referrer,
            String country,
            String deviceType,
            String browser,
            String os,
            String ipHash
    ) {
        this.urlId = urlId;
        this.shortCode = shortCode;
        this.timestamp = timestamp;
        this.referrer = referrer;
        this.country = country;
        this.deviceType = deviceType;
        this.browser = browser;
        this.os = os;
        this.ipHash = ipHash;
    }

    public ClickEvent(
            String shortCode,
            Instant timestamp,
            String referrer,
            String country,
            String deviceType,
            String browser,
            String os,
            String ipHash
    ) {
        this(null, shortCode, timestamp, referrer, country, deviceType, browser, os, ipHash);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUrlId() {
        return urlId;
    }

    public void setUrlId(String urlId) {
        this.urlId = urlId;
    }

    public String getShortCode() {
        return shortCode;
    }

    public void setShortCode(String shortCode) {
        this.shortCode = shortCode;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getReferrer() {
        return referrer;
    }

    public void setReferrer(String referrer) {
        this.referrer = referrer;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public void setDeviceType(String deviceType) {
        this.deviceType = deviceType;
    }

    public String getBrowser() {
        return browser;
    }

    public void setBrowser(String browser) {
        this.browser = browser;
    }

    public String getOs() {
        return os;
    }

    public void setOs(String os) {
        this.os = os;
    }

    public String getIpHash() {
        return ipHash;
    }

    public void setIpHash(String ipHash) {
        this.ipHash = ipHash;
    }

    public String getRuleId() {
        return ruleId;
    }

    public void setRuleId(String ruleId) {
        this.ruleId = ruleId;
    }

    public String getVariantName() {
        return variantName;
    }

    public void setVariantName(String variantName) {
        this.variantName = variantName;
    }
}
