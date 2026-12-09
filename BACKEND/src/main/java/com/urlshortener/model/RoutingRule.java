package com.urlshortener.model;

import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;

/**
 * Embedded conditional or weighted routing rule evaluated on smart short-link redirects.
 */
public class RoutingRule {

    public enum RuleType {
        DEVICE,
        COUNTRY,
        TIME_WINDOW,
        AB_SPLIT
    }

    private String id;
    private String name;
    private RuleType type;

    @Field("destination_url")
    private String destinationUrl;

    @Field("device_type")
    private String deviceType;

    @Field("country_code")
    private String countryCode;

    @Field("start_at")
    private Instant startAt;

    @Field("end_at")
    private Instant endAt;

    private Integer weight;

    public RoutingRule() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public RuleType getType() {
        return type;
    }

    public void setType(RuleType type) {
        this.type = type;
    }

    public String getDestinationUrl() {
        return destinationUrl;
    }

    public void setDestinationUrl(String destinationUrl) {
        this.destinationUrl = destinationUrl;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public void setDeviceType(String deviceType) {
        this.deviceType = deviceType;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public void setCountryCode(String countryCode) {
        this.countryCode = countryCode;
    }

    public Instant getStartAt() {
        return startAt;
    }

    public void setStartAt(Instant startAt) {
        this.startAt = startAt;
    }

    public Instant getEndAt() {
        return endAt;
    }

    public void setEndAt(Instant endAt) {
        this.endAt = endAt;
    }

    public Integer getWeight() {
        return weight;
    }

    public void setWeight(Integer weight) {
        this.weight = weight;
    }
}
