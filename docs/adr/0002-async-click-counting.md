# ADR 0002: Asynchronous Click Counting with Atomic Multi-Instance Flush

## Status
Accepted

## Context
Synchronous MongoDB `$inc` writes on every `GET /{shortCode}` request introduce write contention under high concurrency and directly slow down redirect responses. Conversely, naive `GET` + `DEL` flushes lose clicks arriving mid-flush or double-count across multiple backend replicas.

## Decision
1. `ClickCounterService.recordClick` runs asynchronously on `@Async("clickTaskExecutor")` and increments a Redis hash (`url:clicks:buffer`, field `shortCode`).
2. Every `CLICK_FLUSH_INTERVAL_MS` (default `10000` ms), `flushBufferedClicks()` atomically claims the buffer using Redis `RENAME` (`url:clicks:buffer` -> `url:clicks:buffer:flush:<uuid>`), drains deltas into MongoDB via `MongoTemplate.updateFirst`, and deletes the temporary key.
3. `GET /api/user/urls` merges persisted MongoDB clicks with pending Redis buffer counts for real-time dashboard accuracy.

## Consequences
- **Positive**: Redirect latency is decoupled from MongoDB write latency; concurrent instances never double-flush the same batch; new clicks arriving during a flush go into a fresh `url:clicks:buffer` hash without data loss.
- **Negative**: Up to `CLICK_FLUSH_INTERVAL_MS` of click counts live transiently in Redis if Redis crashes before flushing; if Redis is unavailable, `recordClick` falls back to async direct MongoDB increments.
