package com.urlshortener.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UrlMetricsTest {

    @Test
    void recordsRedirectLatencyCacheRatio429AndFlushLag() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        UrlMetrics metrics = new UrlMetrics(registry);

        metrics.recordRedirectLatency("redirect", TimeUnit.MILLISECONDS.toNanos(12));
        metrics.recordCacheHit();
        metrics.recordCacheHit();
        metrics.recordCacheMiss();
        metrics.recordRateLimit429("/api/create");
        metrics.markClickPending();

        assertEquals(1L, registry.get("urlshortener.redirect.latency").tag("outcome", "redirect").timer().count());
        assertEquals(2.0 / 3.0, registry.get("urlshortener.cache.hit.ratio").gauge().value(), 0.001);
        assertEquals(1.0, registry.get("urlshortener.ratelimit.rejected").tag("endpoint", "/api/create").counter().count());
        assertTrue(registry.get("urlshortener.clicks.flush.lag.seconds").gauge().value() >= 0.0);

        metrics.markClickFlushCompleted(TimeUnit.MILLISECONDS.toNanos(5));
        assertEquals(0.0, registry.get("urlshortener.clicks.flush.lag.seconds").gauge().value(), 0.001);
    }
}
