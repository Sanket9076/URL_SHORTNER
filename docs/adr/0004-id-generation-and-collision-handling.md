# ADR 0004: Base62 ID Generation and Collision Handling

## Status
Accepted

## Context
Short codes must be compact, URL-safe, unpredictable enough to resist sequential enumeration, and guaranteed unique even under concurrent creation or custom-slug races.

## Decision
- Auto-generated codes use `SecureRandom` over a 62-character Base62 alphabet (`0-9A-Za-z`) of length `7` ($62^7 \approx 3.52 \times 10^{12}$ combinations).
- Custom slugs (`3-32` characters, `[a-zA-Z0-9_-]`) require authentication and exclude reserved application routes (`api`, `auth`, `dashboard`, `links`, `error`, `actuator`, `favicon.ico`).
- `MongoIndexConfig` creates a unique index on `short_urls.short_url` at startup (`auto-index-creation: false`).
- `ShortUrlService.saveWithCollisionRetry` catches `DuplicateKeyException`: custom slug conflicts immediately return `HTTP 409 Conflict`, while auto-generated collisions retry up to `5` times.

## Consequences
- **Positive**: Strong uniqueness guarantees enforced by MongoDB even with concurrent writers, clean `409 Conflict` UX for users, and negligible collision probability at normal scale.
- **Negative**: If the keyspace ever grows very dense, code length should be increased from `7` to `8+` characters.
