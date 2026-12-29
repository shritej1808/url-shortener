# AGENTS.md: full context for AI assistants and contributors

Everything needed to continue **url-shortener** (product name "Snip") with no prior conversation. Read it fully and keep it current.

## 1. Purpose
A system-design showcase: hot-path caching, async writes, rate limiting, abuse prevention and privacy-first analytics, in a small, readable Spring Boot app. Users get short links, QR codes and private stats without accounts.

## 2. Stack
Java 21, Spring Boot 3.3 (web, JPA, cache, data-redis, validation, actuator), ZXing core 3.5.3 for QR, H2 by default and Postgres for compose, Redis optional. The static UI uses bento CSS.

## 3. Flows
**Create** `POST /api/links` (`ApiController.create`):
1. `RateLimiter.tryAcquire(clientIp)` (token bucket, `shortener.rate-limit.create-per-minute`, per instance) → 429 with `Retry-After: 60`.
2. `LinkService.create`: `UrlValidator.check(url, ownHost, blockedDomains)` (http/https only, no userinfo, host has a dot or is localhost, not our own host, not a blocked domain or subdomain) → 400.
3. Alias: `Codes.validAlias` (`[A-Za-z0-9_-]{3,32}`, not in `Codes.RESERVED`) → 400; taken → 409. Otherwise a random base62 code of `code-length` (7), retried on collision; after 4 collisions the length grows by 1.
4. `expiresInDays` from 1 to 3650 or null.
5. `manageToken = Codes.token()` (24 random bytes, base64url); stores `sha256(token)` in `ownerTokenHash` (`@JsonIgnore`). The token is returned **once**.

**Redirect** `GET /{code:[A-Za-z0-9_-]{3,33}}` (`RedirectController`):
- `LinkService.resolve(code)` is `@Cacheable("links", key=code, unless=null)` and returns a `Target(id, url, expiresAt, disabled)` record (Serializable for Redis). Unknown → 404, expired or disabled → 410, else 302 with `Cache-Control: private, max-age=0`.
- Records a `Click(linkId, now, device, browser, referrerHost, country)` in `ClickRecorder`'s in-memory queue. **No IP is stored.**

**Clicks** (`ClickRecorder.flush`, `@Scheduled(fixedDelay=1000)` and called before stats): drains up to 5,000 clicks → `saveAll` → `LinkRepository.addClicks(id, n)` for **non-bot** clicks only (an atomic `update … set clicks = clicks + n`).

**Stats** `GET /api/links/{code}/stats` with `X-Manage-Token` (`LinkService.owned` uses a constant-time hash compare) → 403 on a mismatch → `StatsService.stats`: flush, **reload the link** (a stale `clicks` count was a bug caught by tests), 30-day clicks, humans versus bots, daily series (30 entries, zero-filled), top-10 maps for device, browser, referrer and country.

**Delete** `DELETE /api/links/{code}`: owner check → delete clicks and the link → `@CacheEvict("links", code)` → 204.

**QR** `GET /api/links/{code}/qr.png?size=` (120–1024 px, error correction M, cached for 1 day by clients).

## 4. Client info (`web/ClientInfo`)
- IP: `X-Forwarded-For` first hop **only if** `shortener.trust-forwarded-for=true`; else `remoteAddr`.
- Country: `CF-IPCountry`, `CloudFront-Viewer-Country` or `X-Country-Code` (two letters), only when trusted; else `??`.

## 5. Caching and consistency
- Default `spring.cache.type=simple` (ConcurrentMap, per instance, no TTL). With `CACHE_TYPE=redis`: shared cache with a 10-minute TTL.
- **Gotcha:** the Redis starter is on the classpath; `RedisRepositoriesAutoConfiguration` is excluded via `spring.autoconfigure.exclude=${AUTOCONFIG_EXCLUDE:…}`, and the Redis health indicator is off by default (`REDIS_HEALTH=false`) so the app is healthy without Redis. Compose and CI set `AUTOCONFIG_EXCLUDE=""` and `REDIS_HEALTH=true`.
- Multi-instance caveat with `simple` cache: a delete on instance A doesn't evict B's cache. Use Redis when scaling out.
- Rate limiting is per instance (see roadmap).

## 6. File map
| Path | Purpose |
|---|---|
| `ShortenerProperties.java` | `shortener.*` |
| `domain/Link.java`, `Click.java`, repositories | Entities (Link: unique code index; Click: index on linkId and at) |
| `core/Codes.java` | base62, random codes, aliases, tokens, sha256 |
| `core/UrlValidator.java` | Abuse checks |
| `core/RateLimiter.java` | Token bucket with an injectable clock (`LongSupplier`) |
| `core/LinkService.java` | Create, resolve (cached), owned, delete (evict) |
| `core/Qr.java` | PNG generation |
| `analytics/UserAgents.java` | Device, browser and referrer-host heuristics (bots include link-preview fetchers like WhatsApp and facebookexternalhit) |
| `analytics/ClickRecorder.java`, `StatsService.java` | Async writes, aggregation |
| `web/*` | Controllers and client info |
| `resources/static/*` | UI (localStorage key `snip-links` holds code, shortUrl, targetUrl and token) |
| `docker-compose.yml` | Postgres, Redis, 2 app replicas |
| `loadtest/redirect.js` | k6 script (thresholds p95 < 50ms, errors < 1%). **No benchmark results are claimed yet**; run it and record the numbers here |

## 7. Tests
- `CoreTest`: base62 edge cases, aliases, token hash, URL validation cases, token-bucket refill with a fake clock, UA and referrer classification.
- `ShortenerIntegrationTest` (profile `test`: base URL `https://sho.rt`, 5 per minute): create, then 302 with the Location header, 2 human and 1 bot click, stats (403 on a wrong token, totals, devices, referrers, 30 days), QR PNG magic bytes, delete → 404 (cache evicted); alias conflict 409, `javascript:` 400, rate limit 429 on the 6th request from the same IP.
- CI `e2e-redis`: runs the jar against a Redis service and asserts the `links::<code>` key exists after redirects.

## 8. Roadmap
1. **Distributed rate limiting** with Redis (Bucket4j-Redis, or a Lua script).
2. **Safe Browsing check** (Google Safe Browsing API) on create, plus periodic re-checks; disable malicious links.
3. **Custom domains** per user, plus optional accounts (OAuth) that claim existing tokens.
4. **Click pipeline at scale:** Kafka → ClickHouse for analytics; keep the DB for link metadata only.
5. **UTM builder** and per-campaign grouping.
6. **Run k6** in CI against compose and publish the p95 in the README.
7. **Flyway migrations.**

## 9. Verify a change
```bash
mvn -B verify
mvn spring-boot:run   # UI: create → open → stats; curl -I localhost:8080/<code> shows 302
```

## UI theme
The UI uses the shared kit `bento.css` + `theme.js` (identical copies in all of the owner's repos; edit the master copy and re-copy). This app uses `<html data-theme="link">`; themes: bento, ops, finance, bank, chat, ai, link. `theme.js` sets `data-mode` (light/dark) from localStorage key `ui-mode`, falling back to the OS preference, and injects the toggle into `.top`. **Never hard-code colours** in pages or JS: use variables (`--ink`, `--muted`, `--surface`, `--surface-2`, `--line`, `--accent`, `--ok`, `--warn`, `--bad`, `--c1`..`--c5`). For SVG use `style="stroke:var(--c1)"`, because CSS variables don't work in presentation attributes. All URLs in the UI are relative so the app also works behind a path prefix (e.g. `/shritej1808/<app>/`).
