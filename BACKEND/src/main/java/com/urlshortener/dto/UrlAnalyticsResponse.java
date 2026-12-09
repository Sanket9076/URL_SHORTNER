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
        List<CategoryCount> operatingSystems,
        List<CategoryCount> variants
) {
    public UrlAnalyticsResponse(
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
        this(
                urlId,
                shortUrl,
                fullUrl,
                totalClicks,
                clicksOverTime,
                topReferrers,
                countries,
                devices,
                browsers,
                operatingSystems,
                List.of()
        );
    }

    public record DailyClickCount(String date, long clicks) {
    }

    public record CategoryCount(String name, long count) {
    }
}
