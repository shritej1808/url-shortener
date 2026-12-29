# Snip: URL Shortener

**Short links with private analytics, QR codes and no sign-up.** Create a link and you get a one-time *manage token* (only its SHA-256 is stored) that unlocks stats and deletion. Redirects are served from a cache (in-memory, or **Redis** when scaled out), clicks are recorded asynchronously in batches, and creation is rate-limited per IP.

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?logo=springboot&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-cache-DC382D?logo=redis&logoColor=white)
![CI](https://github.com/shritej1808/url-shortener/actions/workflows/ci.yml/badge.svg)

> **AI assistants and new contributors:** read [`AGENTS.md`](AGENTS.md) first. It covers the request flows, caching and consistency trade-offs, security decisions, the file map and the roadmap.

## System design at a glance
```
POST /api/links ─► rate limit (token bucket / IP) ─► validate URL ─► random base62 code ─► DB ─► {shortUrl, manageToken}
GET /{code}     ─► cache "links" (Redis or in-memory) ─hit─► 302 Location   (no DB query on the hot path)
                         └─miss─► DB ─► cache                └─► enqueue Click ─► batch insert every 1s
GET /api/links/{code}/stats (X-Manage-Token) ─► flush queue ─► 30-day aggregates (devices, browsers, referrers, countries)
```

| Decision | Why |
|---|---|
| Random 7-char base62 (62⁷ ≈ 3.5×10¹²) | Codes can't be enumerated like sequential ids |
| **302**, not 301 | Browsers would cache a 301 forever, so clicks and deletion would stop working |
| Manage token instead of accounts | Private stats with zero sign-up friction; the token is hashed at rest |
| Async batched click writes | Keeps redirects fast; at most about 1s of clicks at risk on a crash |
| No IP stored | Privacy: only device, browser, referrer host and country (from a trusted proxy) |
| Blocks `javascript:`, `user@host` URLs, other shorteners | Basic phishing and abuse protection |

## Features
- Custom aliases, expiry (→ **410 Gone**), deletion (cache evicted).
- **QR code** PNG per link (ZXing).
- Analytics: 30-day daily chart, devices, browsers, referrers, countries; **bot and link-preview hits counted separately**.
- Bento-style UI; "My links" are kept in the browser's localStorage.
- Docker Compose with Postgres, Redis and 2 replicas; a k6 load-test script.

## Quick start
```bash
mvn spring-boot:run        # H2 + in-memory cache → http://localhost:8080
```
Scaled-out setup: `docker compose up --build` (Postgres, Redis, 2 app instances on ports 8080–8081).

Load test (needs k6): see `loadtest/redirect.js` (target p95 < 50ms for redirects).

## API
| Method | Path | Notes |
|---|---|---|
| POST | `/api/links` `{url, alias?, expiresInDays?}` | 201 `{code, shortUrl, manageToken}` · 400 · 409 alias taken · 429 |
| GET | `/{code}` | 302 · 404 · 410 |
| GET | `/api/links/{code}/stats` | header `X-Manage-Token` |
| DELETE | `/api/links/{code}` | header `X-Manage-Token` → 204 |
| GET | `/api/links/{code}/qr.png?size=320` | Public |

## Configuration
| Env | Default | |
|---|---|---|
| `BASE_URL` | `http://localhost:8080` | Used in short URLs and QR codes |
| `CACHE_TYPE` / `REDIS_HOST` | `simple` / `localhost` | `redis` to share the cache across instances (also set `AUTOCONFIG_EXCLUDE=""`) |
| `RATE_CREATE_PER_MIN` | 20 | Links per IP per minute |
| `TRUST_X_FORWARDED_FOR` | false | Only behind your own proxy (enables real IP and country headers) |
| `BLOCKED_DOMAINS` | `bit.ly,tinyurl.com` | |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | H2 file | Postgres supported |

## Local development (IDE)
1. Install JDK 21 and Maven 3.9+. IntelliJ: open `pom.xml` and run `ShortenerApplication`. VS Code: use the Java and Spring Boot packs.
2. `mvn verify`: unit tests (codes, URL validation, token bucket, UA parsing) and an integration test (create → redirect → stats → QR → delete; alias, expiry and rate limit).
3. Optional Redis locally: `docker run -p 6379:6379 redis:7-alpine` and `CACHE_TYPE=redis AUTOCONFIG_EXCLUDE= mvn spring-boot:run`.

## License
MIT
