# ADR 0005: Atomic Redis Sliding Window Rate Limiting Over Fixed Window

## Status
Accepted

## Context
Fixed-window counters (`INCR` + `EXPIRE`) allow up to $2\times$ the configured burst at window boundaries (e.g., 20 requests at `00:59` and 20 more at `01:00`). Additionally, trusting raw `X-Forwarded-For` headers lets callers spoof IPs to bypass rate limits.

## Decision
- `RateLimitService` executes an atomic Redis Lua script using a sorted set (`ZREMRANGEBYSCORE` + `ZCARD` + `ZADD` + `PEXPIRE`) for a true sliding window, returning exact `Retry-After` seconds when rejected (`HTTP 429`).
- `ClientIpResolver` only trusts forwarded headers (`X-Forwarded-For`, `X-Real-IP`) when `TRUSTED_PROXY_COUNT > 0`, walking backwards from the right of the proxy chain; otherwise it uses `request.getRemoteAddr()`.
- Rate limits apply per IP and per authenticated user on `POST /api/create` and per IP on `/api/auth/login` and `/api/auth/register`.

## Consequences
- **Positive**: Eliminates boundary-burst bypasses, prevents race conditions via single-round-trip Lua execution, and blocks `X-Forwarded-For` spoofing.
- **Negative**: Sorted-set entries use slightly more Redis memory per active key than a single integer counter; when Redis is down, `RateLimitService` falls back to per-instance local sliding-window deques.
