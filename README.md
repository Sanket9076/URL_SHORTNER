# URL Shortener

A full-stack, production-ready URL shortener built with **Java 21**, **Spring Boot 3.4**, **Spring Security**, **MongoDB**, **Redis**, and **React 18 + Vite**.

## Live Demo

> **Live Demo (Placeholder)**
> - **Frontend**: `https://your-app.vercel.app` *(deploy via Vercel — see [DEPLOYMENT_GUIDE.md](DEPLOYMENT_GUIDE.md))*
> - **Backend API**: `https://your-api.onrender.com` *(deploy via Render Docker — see [DEPLOYMENT_GUIDE.md](DEPLOYMENT_GUIDE.md))*

![URL Shortener Demo](demo.webp)

---

## Architecture

```mermaid
flowchart LR
    Client["Client Browser / k6"] -->|HTTPS| Frontend["React 18 + Vite (Nginx / Vercel)"]
    Client -->|"GET /{shortCode}"| Backend["Spring Boot 3.4 API"]
    Frontend -->|"REST + HttpOnly JWT Cookie"| Backend

    Backend -->|"1. Rate Limit + Cache Lookup"| Redis["Redis 7 (Cache, Rate Limit, Click Buffer)"]
    Backend -->|"2. Cache Miss / Auth / CRUD"| Mongo["MongoDB 7 (users, short_urls, click_events)"]
    Backend -->|"3. Async Click & Event Write"| AsyncPool["@Async clickTaskExecutor"]
    AsyncPool -->|"HINCRBY url:clicks:buffer"| Redis
    AsyncPool -->|"Save anonymized ClickEvent"| Mongo
    Scheduler["@Scheduled Flush (10s)"] -->|"Batch $inc clicks"| Mongo
    Backend -.->|"Optional threat check"| SafeBrowsing["Google Safe Browsing API"]
```

---

## Features

- **JWT Authentication**: Register, login, logout, and session inspection (`/api/auth/me`) using BCrypt password hashing and `HttpOnly` JWT cookies.
- **URL Shortening & Custom Slugs**: Anonymous 7-character Base62 code generation and authenticated custom slugs (`3-32` chars, reserved-route protection).
- **Redis Caching & Async Click Counting**: Sub-millisecond cached redirects (`url:dest:{shortCode}`) with automatic invalidation on edit/delete and `@Async` + `@Scheduled` buffered click persistence.
- **Rate Limiting & Abuse Protection**: Redis-backed per-IP and per-user rate limiting (`HTTP 429` + `Retry-After`), strict URL validation (scheme allowlist, max length, localhost/private/CGNAT IP blocking), and optional Google Safe Browsing API integration.
- **Richer Per-Link Analytics**: Stores anonymized `ClickEvent` records (SHA-256 salted IP hash, referrer host, country header, device type, browser, OS) and visualizes them per link with Recharts (`LineChart`, `PieChart`, `BarChart`) and date-range filters.
- **Advanced Link Controls**: Optional expiry timestamp and max-click cap (`HTTP 410 Gone` page), optional BCrypt password-protected links (`/{shortCode}/unlock`), PNG QR code generation & download (`/api/urls/{id}/qr`), and destination URL editing (`PATCH /api/urls/{id}`).

---

## Design Decisions

### Why Redis?
Redirect traffic is overwhelmingly read-heavy (`GET /{shortCode}`). Caching `shortCode -> destinationUrl` in Redis keeps hot redirects off MongoDB, while Redis's atomic `INCR` + `EXPIRE` primitives let multiple stateless backend replicas share consistent rate-limit counters. When Redis is unavailable, `UrlCacheService`, `ClickCounterService`, and `RateLimitService` degrade gracefully to MongoDB / local buckets so the service stays available.

### Why Async Click Counting?
Updating MongoDB synchronously on every redirect adds write-lock contention and slows down `302` responses. Instead, `ClickCounterService.recordClick` runs on a dedicated `@Async("clickTaskExecutor")` pool and increments a Redis hash (`url:clicks:buffer`). Every 10 seconds (`CLICK_FLUSH_INTERVAL_MS`), `flushBufferedClicks()` persists deltas to MongoDB and atomically subtracts *only* the flushed delta (`HINCRBY -delta`), preserving concurrent clicks that arrive mid-flush. `GET /api/user/urls` merges buffered Redis counts with MongoDB counts so the dashboard stays accurate in real time.

### How Rate Limiting Works
`RateLimitFilter` executes right after `JwtAuthenticationFilter` (so authenticated `UserPrincipal` IDs are already resolved):
- **`POST /api/create`**: Enforces both a per-IP and per-user window (`RATE_LIMIT_CREATE_CAPACITY` / `RATE_LIMIT_CREATE_WINDOW_SECONDS`, default `20` per `60s`).
- **`POST /api/auth/login` & `/api/auth/register`**: Enforces a per-IP window (`RATE_LIMIT_AUTH_CAPACITY` / `RATE_LIMIT_AUTH_WINDOW_SECONDS`, default `10` per `60s`).
- Exceeding a limit immediately returns `HTTP 429 Too Many Requests` with a `Retry-After` header.

---

## API Reference

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | Public | Register user, hash password with BCrypt, set `accessToken` cookie |
| `POST` | `/api/auth/login` | Public | Verify credentials and set `accessToken` cookie |
| `POST` | `/api/auth/logout` | Public | Clear `accessToken` cookie |
| `GET` | `/api/auth/me` | Required | Return current authenticated user |
| `POST` | `/api/create` | Optional | Shorten URL (custom `slug`, `expiresAt`, `maxClicks`, `password` require auth) |
| `GET` | `/api/user/urls` | Required | List user's shortened links with live click counts |
| `PATCH` | `/api/urls/{id}` | Required | Update destination URL (owner only, evicts Redis cache) |
| `DELETE` | `/api/urls/{id}` | Required | Delete link (owner only, evicts Redis cache & buffer) |
| `GET` | `/api/urls/{id}/qr` | Required | Download PNG QR code for the short link (`size` query param supported) |
| `GET` | `/api/urls/{id}/analytics` | Required | Aggregated clicks over time, referrers, countries, devices, browsers, OS |
| `GET` | `/{shortCode}` | Public | Resolve short link (`302` redirect, `410` expired, or `200` password prompt) |
| `POST` | `/{shortCode}/unlock` | Public | Verify link password and `302` redirect |

---

## Running with Docker Compose

1. Copy the environment template and set a strong `JWT_SECRET` and `ANALYTICS_SALT`:
   ```bash
   cp .env.example .env
   ```
2. Start MongoDB, Redis, Spring Boot backend, and React/Nginx frontend:
   ```bash
   docker compose up --build
   ```
3. Open `http://localhost:5173` (Frontend) and `http://localhost:8080` (Backend).

### Running Locally Without Docker
- **Backend** (requires Java 21, Maven 3.9+, MongoDB, and optionally Redis):
  ```bash
  cd BACKEND
  mvn spring-boot:run
  ```
- **Frontend**:
  ```bash
  cd FRONTEND
  npm install
  npm run dev
  ```
- **Tests**:
  ```bash
  cd BACKEND
  mvn test
  ```

---

## Load Testing (`k6`) — With vs. Without Redis

Run the included k6 script against a running backend:
```bash
k6 run k6/redirect-test.js
```

| Configuration | Redirect Lookup Path | Click Write Path | Performance Characteristics |
| --- | --- | --- | --- |
| **Without Redis** (MongoDB-only fallback) | Synchronous MongoDB query on `short_urls.short_url` per request | Synchronous MongoDB `updateFirst` per click | Higher p95/p99 latency under 100+ VUs due to per-request DB round-trips and write contention |
| **With Redis + Async Counting** | In-memory Redis `GET url:dest:{shortCode}` on cache hit | Non-blocking `@Async` Redis `HINCRBY`, batch-flushed every 10s | Sub-50ms p95 redirect target with MongoDB isolated from the hot read/write path |

---

## How I'd Scale This

1. **Database Sharding**: Shard MongoDB `short_urls` by hashed `short_url` for uniform key distribution on redirect lookups, and shard `click_events` on `{ short_code: 1, timestamp: 1 }` with a TTL index for automatic raw-event retention.
2. **Read Replicas & Redis Cluster**: Route `GET /api/user/urls` and `/api/urls/{id}/analytics` queries to MongoDB secondary read replicas, and move Redis to a clustered/replicated topology so cache + rate-limit state scales horizontally.
3. **CDN / Edge Redirects**: Push public, unrestricted `shortCode -> destinationUrl` mappings to an edge KV store (e.g., Cloudflare Workers / CloudFront Functions) so `302` redirects terminate at the nearest PoP in single-digit milliseconds.
4. **Event Streaming for Analytics**: Replace in-process `@Async` `ClickEvent` writes with a durable message queue (Kafka / SQS) feeding a batch consumer or OLAP store (ClickHouse) for high-volume click telemetry.
