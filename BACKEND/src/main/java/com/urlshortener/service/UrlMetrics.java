package com.urlshortener.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Central Micrometer instrumentation for redirects, cache hit ratio, rate-limit 429s,
 * and click-buffer flush lag.
 */
@Component
public class UrlMetrics {

    private final MeterRegistry registry;
    private final Counter cacheHits;
    private final Counter cacheMisses;
    private final AtomicLong hitCount = new AtomicLong(0);
    private final AtomicLong missCount = new AtomicLong(0);
    private final AtomicLong lastFlushEpochMs = new AtomicLong(System.currentTimeMillis());
    private final AtomicBoolean bufferHasPending = new AtomicBoolean(false);
    private final Timer flushTimer;

    public UrlMetrics() {
        this(new SimpleMeterRegistry());
    }

    @Autowired
    public UrlMetrics(ObjectProvider<MeterRegistry> registryProvider) {
        this(registryProvider.getIfAvailable(SimpleMeterRegistry::new));
    }

    public UrlMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.cacheHits = Counter.builder("urlshortener.cache.requests")
                .description("Short URL cache lookups")
                .tag("result", "hit")
                .register(registry);
        this.cacheMisses = Counter.builder("urlshortener.cache.requests")
                .description("Short URL cache lookups")
                .tag("result", "miss")
                .register(registry);

        Gauge.builder("urlshortener.cache.hit.ratio", this, UrlMetrics::computeCacheHitRatio)
                .description("Ratio of Redis cache hits to total redirect lookups")
                .register(registry);

        Gauge.builder("urlshortener.clicks.flush.lag.seconds", this, UrlMetrics::computeFlushLagSeconds)
                .description("Seconds elapsed since the last click buffer flush while clicks are pending")
                .register(registry);

        this.flushTimer = Timer.builder("urlshortener.clicks.flush.duration")
                .description("Duration of click buffer flush cycles to MongoDB")
                .register(registry);
    }

    public void recordRedirectLatency(String outcome, long durationNanos) {
        Timer.builder("urlshortener.redirect.latency")
                .description("End-to-end redirect resolution latency")
                .tag("outcome", outcome)
                .publishPercentileHistogram()
                .serviceLevelObjectives(
                        Duration.ofMillis(5),
                        Duration.ofMillis(10),
                        Duration.ofMillis(25),
                        Duration.ofMillis(50),
                        Duration.ofMillis(100),
                        Duration.ofMillis(250)
                )
                .register(registry)
                .record(Math.max(0L, durationNanos), TimeUnit.NANOSECONDS);
    }

    public void recordCacheHit() {
        hitCount.incrementAndGet();
        cacheHits.increment();
    }

    public void recordCacheMiss() {
        missCount.incrementAndGet();
        cacheMisses.increment();
    }

    public void recordRateLimit429(String endpoint) {
        Counter.builder("urlshortener.ratelimit.rejected")
                .description("Requests rejected with HTTP 429 Too Many Requests")
                .tag("endpoint", endpoint)
                .register(registry)
                .increment();
    }

    public void markClickPending() {
        bufferHasPending.set(true);
    }

    public void markClickFlushCompleted(long durationNanos) {
        bufferHasPending.set(false);
        lastFlushEpochMs.set(System.currentTimeMillis());
        flushTimer.record(Math.max(0L, durationNanos), TimeUnit.NANOSECONDS);
    }

    public double computeCacheHitRatio() {
        long hits = hitCount.get();
        long total = hits + missCount.get();
        return total == 0 ? 0.0 : (double) hits / total;
    }

    public double computeFlushLagSeconds() {
        if (!bufferHasPending.get()) {
            return 0.0;
        }
        long lagMs = Math.max(0L, System.currentTimeMillis() - lastFlushEpochMs.get());
        return lagMs / 1000.0;
    }
}
