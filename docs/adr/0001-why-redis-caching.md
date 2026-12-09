# ADR 0001: Use Redis for Redirect Caching and Shared State

## Status
Accepted

## Context
Shortened link redirects (`GET /{shortCode}`) are overwhelmingly read-heavy compared to link creation. Querying MongoDB on every redirect increases p95/p99 latency and places unnecessary read load on the primary database. Additionally, multi-instance deployments need shared state for rate limiting and click buffering.

## Decision
Use Redis (`StringRedisTemplate`) to cache:
- Standard unrestricted links (`url:dest:{shortCode}` -> destination URL)
- Smart Links (`url:smart:{shortCode}` -> JSON of default URL + routing rules)
- Shared rate-limit windows and buffered click counters

All Redis-backed services (`UrlCacheService`, `RateLimitService`, `ClickCounterService`) catch `DataAccessException` and degrade gracefully to MongoDB and local in-memory buckets when Redis is unreachable.

## Consequences
- **Positive**: Sub-millisecond cache hits on hot links; horizontal scaling across stateless backend replicas; resilient `302` availability during Redis outages (verified by `RedisChaosIntegrationTest`).
- **Negative**: Requires cache eviction on link edits, rule updates, and deletions; restricted links (expiry, max-clicks, password) bypass the direct cache so enforcement checks always run.
