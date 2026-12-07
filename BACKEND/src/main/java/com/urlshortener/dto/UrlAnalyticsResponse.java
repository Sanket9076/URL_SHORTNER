package com.urlshortener.dto;

import java.util.List;

/**
 * Aggregated analytics payload for a shortened URL within a requested date range.
 */
public record UrlAnalyticsResponse(
        String urlId,
        String shortUrl,
        String fullUrl,
        long totalClicks,
        List<DailyClickCount> clicksOverTime,
        List<CategoryCount> topReferrers,
        List<CategoryCount> countries,
        List<CategoryCount> devices,
        List<CategoryCount> browsers,
        List<CategoryCount> operatingSystems
) {
    public record DailyClickCount(String date, long clicks) {
    }

    public record CategoryCount(String name, long count) {
    }
}
