# ADR 0003: Use HTTP 302 Found Instead of 301 Moved Permanently

## Status
Accepted

## Context
Browsers and intermediate proxies aggressively cache `301 Moved Permanently` responses, bypassing the origin shortener on subsequent visits.

## Decision
All short-link redirects return `HTTP 302 Found` (`HttpStatus.FOUND`) with a `Location` header.

## Consequences
- **Positive**:
  - Every click reaches the backend so click counts and `ClickEvent` analytics (device, country, referrer, Smart Link variant) remain accurate.
  - Owners can edit destination URLs (`PATCH /api/urls/{id}`) or update Smart Link routing rules (`PUT /api/urls/{id}/rules`) and have changes take effect immediately.
  - Expiry timestamps, max-click limits (`410 Gone`), and password gates (`/{shortCode}/unlock`) can be enforced dynamically.
- **Negative**: Clients do not cache the redirect locally, increasing origin request volume compared to `301`.
