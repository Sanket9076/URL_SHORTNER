# URL Shortener

A full-stack, production-ready URL shortener built with **Java 21**, **Spring Boot 3.4.5**, **Spring Security**, **MongoDB**, **Redis**, and **React 18 + Vite 6 + Tailwind 4**.

## Live Demo

- **Frontend (Vercel)**: https://url-shortner-one-lime.vercel.app
- **Backend API (Render)**: https://url-shortner-a56r.onrender.com

![URL Shortener Demo](demo.webp)

---

## Architecture

```mermaid
flowchart LR
    Client["Client Browser / k6"] -->|HTTPS| Frontend["React 18 + Vite (Lazy Routes + CSS Fallback)"]
    Client -->|"GET /{shortCode}"| Backend["Spring Boot 3.4.5 API"]
    Frontend -->|"REST + HttpOnly JWT Cookie"| Backend

    Backend -->|"1. Trusted IP + Lua Sliding Window + Cache"| Redis["Redis 7 (Dest/Smart Cache, Rate Limit, Click Buffer)"]
    Backend -->|"2. Cache Miss / Smart Rules / Auth / CRUD"| Mongo["MongoDB 7 (users, short_urls, click_events TTL)"]
    Backend -->|"3. Async Click & Event Write"| AsyncPool["@Async clickTaskExecutor"]
    AsyncPool -->|"HINCRBY url:clicks:buffer"| Redis
    AsyncPool -->|"Save ClickEvent (variant, hashed IP)"| Mongo
    Scheduler["@Scheduled Flush (10s)"] -->|"Atomic RENAME + Batch $inc"| Mongo
    Backend -.->|"Optional threat check"| SafeBrowsing["Google Safe Browsing API"]
    Prometheus["Prometheus (monitoring profile)"] -->|"/actuator/prometheus (Bearer token)"| Backend
    Grafana["Grafana Dashboard"] -->|PromQL| Prometheus
```

---

## Features

- **JWT Authentication & Production Safety**: Register, login, logout, and session inspection (`/api/auth/me`) using BCrypt password hashing, `HttpOnly` JWT cookies (`SameSite=None; Secure` in `prod` profile), and fail-fast startup validation (`ConfigSafetyValidator`) that blocks dev/placeholder `JWT_SECRET` and `ANALYTICS_SALT` in `prod`.
- **URL Shortening & Custom Slugs**: Anonymous 7-character Base62 `SecureRandom` codes and authenticated custom slugs (`3-32` chars, reserved-route protection), backed by startup-created MongoDB unique indexes and `DuplicateKeyException` collision retries.
- **Smart Links (Conditional & A/B Routing)**: Per-link routing rules (`PUT /api/urls/{id}/rules`, max 10 rules, validated destinations, cached in Redis) evaluated in strict priority order: `DEVICE` (`iOS` / `Android` / `Desktop`) -> `COUNTRY` -> `TIME_WINDOW` -> `AB_SPLIT` (weighted) -> Default URL.
- **Redis Caching & Atomic Multi-Instance Click Counting**: Sub-millisecond cached redirects (`url:dest:{shortCode}` and `url:smart:{shortCode}`) with graceful MongoDB fallback when Redis is down, plus atomic Redis `RENAME` click buffer flushing.
- **Sliding-Window Rate Limiting & Abuse Protection**: Atomic Redis Lua sliding-window limiter (`HTTP 429` + `Retry-After`) with `ClientIpResolver` (`TRUSTED_PROXY_COUNT`) to prevent `X-Forwarded-For` spoofing, strict URL/SSRF validation, and optional Google Safe Browsing API checks.
- **Per-Link & Per-Variant Analytics**: Anonymized `ClickEvent` records (salted SHA-256 IP hash, referrer host, country header, device, browser, OS, Smart Link variant) with configurable MongoDB TTL retention (`CLICK_EVENT_RETENTION_DAYS`) and Recharts visualizations.
- **Advanced Link Controls**: Optional expiry timestamp and max-click cap (`HTTP 410 Gone`), BCrypt password-protected links (`/{shortCode}/unlock`), PNG QR codes (`/api/urls/{id}/qr`), and destination editing (`PATCH /api/urls/{id}`).
- **Observability**: Micrometer + secured `/actuator/prometheus` (`METRICS_TOKEN`) tracking redirect latency histograms, Redis cache hit ratio, HTTP 429 counts, and click flush lag, paired with a Docker Compose `monitoring` profile (Prometheus + provisioned Grafana dashboard).

---

## Architecture Decision Records (ADRs)

| ADR | Topic | Link |
| --- | --- | --- |
| 0001 | Why Redis for Caching & Shared State | [0001-why-redis-caching.md](docs/adr/0001-why-redis-caching.md) |
| 0002 | Async Click Counting & Atomic `RENAME` Flush | [0002-async-click-counting.md](docs/adr/0002-async-click-counting.md) |
| 0003 | HTTP `302 Found` vs `301 Moved Permanently` | [0003-302-vs-301-redirects.md](docs/adr/0003-302-vs-301-redirects.md) |
| 0004 | Base62 ID Generation & Collision Handling | [0004-id-generation-and-collision-handling.md](docs/adr/0004-id-generation-and-collision-handling.md) |
| 0005 | Sliding Window vs Fixed Window Rate Limiting | [0005-fixed-vs-sliding-window-rate-limiting.md](docs/adr/0005-fixed-vs-sliding-window-rate-limiting.md) |

---

## API Reference

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | Public | Register user, hash password with BCrypt, set `accessToken` cookie |
| `POST` | `/api/auth/login` | Public | Verify credentials and set `accessToken` cookie |
| `POST` | `/api/auth/logout` | Public | Clear `accessToken` cookie |
| `GET` | `/api/auth/me` | Required | Return current authenticated user |
| `POST` | `/api/create` | Optional | Shorten URL (custom `slug`, `expiresAt`, `maxClicks`, `password` require auth) |
| `GET` | `/api/user/urls` | Required | List user's shortened links with live click counts and Smart Rules |
| `PATCH` | `/api/urls/{id}` | Required | Update destination URL (owner only, evicts Redis cache) |
| `PUT` | `/api/urls/{id}/rules` | Required | Replace Smart Link routing rules (owner only, evicts & refreshes Redis cache) |
| `DELETE` | `/api/urls/{id}` | Required | Delete link (owner only, evicts Redis cache & buffer) |
| `GET` | `/api/urls/{id}/qr` | Required | Download PNG QR code for the short link (`size` query param supported) |
| `GET` | `/api/urls/{id}/analytics` | Required | Aggregated clicks over time, referrers, countries, devices, browsers, OS, and Smart Link variants |
| `GET` | `/{shortCode}` | Public | Resolve short link (`302` redirect, `410` expired, or `200` password prompt) |
| `POST` | `/{shortCode}/unlock` | Public | Verify link password and `302` redirect |
| `GET` | `/actuator/prometheus` | Metrics Token / Auth | Prometheus scrape endpoint (`Authorization: Bearer <METRICS_TOKEN>`) |

---

## Running with Docker Compose

1. Copy the environment template and set strong `JWT_SECRET` and `ANALYTICS_SALT`:
   ```bash
   cp .env.example .env
   ```
2. Start MongoDB, Redis, Spring Boot backend, and React/Nginx frontend:
   ```bash
   docker compose up --build
   ```
3. *(Optional)* Start with Prometheus (`:9090`) and Grafana (`:3000`):
   ```bash
   docker compose --profile monitoring up --build
   ```
4. Open `http://localhost:5173` (Frontend) and `http://localhost:8080` (Backend).

---

## Load Testing (`k6`) — With vs. Without Redis

Run [k6/redirect-test.js](k6/redirect-test.js) (`10s` ramp to 25 VUs -> `30s` at 100 VUs -> `10s` ramp down):

```bash
# Redis ON (default docker-compose stack)
k6 run k6/redirect-test.js

# Redis OFF (stop redis container to benchmark MongoDB-only fallback)
docker compose stop redis
k6 run k6/redirect-test.js
docker compose start redis
```

| Mode | Flag / Setup | Machine Specs | Date | req/s | p95 | p99 | Error Rate |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **Redis ON** | `REDIS_HOST=redis` (cache + Lua limiter + buffer) | *Pending run (k6 & Docker unavailable in local build env)* | — | — | — | — | — |
| **Redis OFF** | `docker compose stop redis` (MongoDB fallback) | *Pending run (k6 & Docker unavailable in local build env)* | — | — | — | — | — |

---

## Threat Model

| Threat | Mitigation |
| --- | --- |
| **SSRF via shortened destinations** | `UrlValidationService` enforces `http`/`https` allowlist, max length (`2048`), blocks `localhost`, loopback, link-local, RFC1918 private ranges, and CGNAT IPs on both link creation and Smart Link rules. |
| **Rate-limit bypass via `X-Forwarded-For` spoofing** | `ClientIpResolver` ignores forwarded headers unless `TRUSTED_PROXY_COUNT > 0`, walking backwards from the right of the proxy chain. |
| **Token theft / XSS** | JWTs are stored in `HttpOnly` cookies (`SameSite=None; Secure` in `prod`), never `localStorage`. |
| **Weak production secrets** | `ConfigSafetyValidator` fails fast on startup if `prod` profile runs with default/example/short `JWT_SECRET` or `ANALYTICS_SALT`. |
| **Unauthorized metrics scraping** | `/actuator/prometheus` requires authentication or a constant-time-verified `METRICS_TOKEN` (`MetricsTokenFilter`). |
| **PII exposure in click logs** | Raw client IPs are never stored; `AnalyticsService` stores salted SHA-256 hashes (`ANALYTICS_SALT`) and `MongoIndexConfig` enforces a TTL index (`CLICK_EVENT_RETENTION_DAYS`). |
| **Malicious phishing URLs** | Optional Google Safe Browsing v4 check behind `SAFE_BROWSING_ENABLED=true`. |

---

## Known Limitations

- **Buffered click durability window**: Up to `CLICK_FLUSH_INTERVAL_MS` (`10s` default) of click increments reside in Redis before flushing to MongoDB; a hard Redis crash before flush loses that window.
- **In-process async analytics**: `ClickEvent` persistence uses Spring `@Async` rather than an external durable broker (Kafka/SQS), so a JVM crash mid-flight can drop in-memory queued events.
- **Header-based GeoIP**: Country detection relies on upstream CDN/proxy headers (`CF-IPCountry`, `X-Vercel-IP-Country`, `CloudFront-Viewer-Country`, `X-Country-Code`) rather than an embedded MaxMind GeoIP database.
- **Per-instance fallback rate limiting**: When Redis is unreachable, `RateLimitService` falls back to per-JVM sliding-window deques rather than a globally synchronized counter.

---

## How I'd Scale This

1. **Database Sharding**: Shard MongoDB `short_urls` by hashed `short_url` for uniform key distribution on redirect lookups, and shard `click_events` on `{ short_code: 1, timestamp: 1 }` with the TTL index for automatic retention.
2. **Read Replicas & Redis Cluster**: Route `GET /api/user/urls` and `/api/urls/{id}/analytics` queries to MongoDB secondary read replicas, and move Redis to a clustered/replicated topology.
3. **CDN / Edge Redirects**: Push public, unrestricted `shortCode -> destinationUrl` mappings to an edge KV store (e.g., Cloudflare Workers / CloudFront Functions) so `302` redirects terminate at the nearest PoP.
4. **Event Streaming for Analytics**: Replace in-process `@Async` `ClickEvent` writes with Kafka/SQS feeding a batch consumer or OLAP store (ClickHouse) for high-volume click telemetry.
