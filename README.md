# Vigil

A small, self-hosted uptime monitor with a public status page. One jar, one port, no other services to run.

A *vigil* is a watch kept through the night: Vigil keeps watch over your services, so you don't have to.

![The status page in light mode](docs/status-light.png)

Vigil checks your websites, APIs and TCP ports on a schedule, keeps 90 days of history, shows it on a clean status
page your users can bookmark, and posts to Slack, Discord or any webhook when something goes down and when it comes
back. It is made for the handful to few dozen services a small team or a side project runs: start it, add monitors
on the admin page, put the badge in your README.

## Features

- **HTTP(S) and TCP checks** with a per-monitor interval, timeout, expected status codes (`200-299,404`) and an
  optional "body must contain" keyword. The timeout covers the whole check, body included, so a server that stalls
  halfway through a response can't hang it.
- **No flapping alerts.** A monitor goes down only after N failures in a row (2 by default), and the first good
  check closes the incident.
- **Public status page** with a 90-day uptime bar per service, 24h / 30d / 90d uptime, a response-time chart, the
  latest checks and an incident history. Light and dark mode, works on phones, readable by screen readers.
- **Webhook alerts** for Slack, Discord or any endpoint that takes JSON, retried when delivery fails.
- **README badges** for current state or 30-day uptime.
- **Admin page and REST API**, guarded by a bearer token. Private monitors are checked and alerted on but never
  shown publicly.
- **H2 out of the box, Postgres with one setting.** Raw results are pruned after 30 days; daily summaries are kept,
  so the 90-day bars survive.

```
Spring Boot 3.5 · Java 21 (virtual threads) · Flyway · Vue 3 + TypeScript + Vite
```

| Dark mode | On a phone | A service's own page |
|---|---|---|
| ![Dark mode](docs/status-dark.png) | ![On a phone](docs/status-mobile-dark.png) | ![Service page](docs/monitor-light.png) |

## Quick start

Vigil needs Java 21. Download `vigil-<version>.jar` from the
[releases page](https://github.com/ryanputraa/vigil/releases), or build it [from source](#from-source).

**Try it with made-up data.** The `demo` profile starts on an in-memory database with six monitors and 90 days of
history. The admin token is `demo`, and nothing is written to disk.

```bash
java -jar vigil-0.1.0.jar --spring.profiles.active=demo
```

**Run it for real:**

```bash
VIGIL_ADMIN_TOKEN=change-me java -jar vigil-0.1.0.jar
```

Then open:

- `http://localhost:8080/` for the status page
- `http://localhost:8080/admin` to add monitors (sign in with the token)

Data goes to `./data/vigil.mv.db` (H2) in the directory you start it from. If you don't set
`VIGIL_ADMIN_TOKEN`, Vigil makes a new one at every start and prints it to the log.

### With Docker

```bash
docker build -t vigil .
docker run -d --name vigil -p 8080:8080 -v vigil-data:/app/data -e VIGIL_ADMIN_TOKEN=change-me vigil
```

Release builds are also published as `ghcr.io/ryanputraa/vigil`.

With Postgres, use [`deploy/docker-compose.yml`](deploy/docker-compose.yml):

```bash
cd deploy
VIGIL_ADMIN_TOKEN=change-me docker compose up -d
```

### From source

You need Java 21 and Node 22.

```bash
cd frontend && npm ci && npm run build   # writes into backend/src/main/resources/static
cd ../backend && ./gradlew bootJar
VIGIL_ADMIN_TOKEN=change-me java -jar build/libs/vigil-0.1.0.jar
```

## Adding monitors

On the admin page:

![The admin page](docs/admin-light.png)

Or with the API:

```bash
curl -X POST http://localhost:8080/api/monitors \
  -H "Authorization: Bearer change-me" -H "Content-Type: application/json" \
  -d '{"name": "Shop", "type": "HTTP", "target": "https://shop.example.com", "keyword": "Add to cart"}'

curl -X POST http://localhost:8080/api/monitors \
  -H "Authorization: Bearer change-me" -H "Content-Type: application/json" \
  -d '{"name": "Database", "type": "TCP", "target": "db.internal:5432", "publicVisible": false}'
```

[`deploy/seed.sh`](deploy/seed.sh) adds a few examples.

| Field | Default | Notes |
|---|---|---|
| `name` | required | Shown on the status page, up to 120 characters |
| `type` | required | `HTTP` or `TCP` |
| `target` | required | A full `http(s)://` URL, or `host:port` (`[::1]:6379` for IPv6) |
| `slug` | from the name | Lowercase letters, digits and dashes. Used in `/m/<slug>` and badge URLs |
| `intervalSeconds` | 60 | 10 to 86400 |
| `timeoutMs` | 10000 | 100 to 60000. Covers connecting, the headers and, with a keyword, reading the body |
| `expectedStatus` | `200-399` | HTTP only. Codes and ranges, e.g. `200-299,404` |
| `keyword` | none | HTTP only. Up only if the first 1 MB of the body contains this text (case-sensitive) |
| `failureThreshold` | 2 | 1 to 10 failures in a row before it counts as down |
| `publicVisible` | true | `false` checks it and alerts on it, but keeps it off the status page and badges |
| `enabled` | true | `false` pauses it |

HTTP checks send a `GET` with the user agent `vigil/0.1 (+uptime monitor)` and follow redirects (except from
HTTPS to HTTP). A monitor without a keyword stops reading at the response headers.

## Alerts

Add webhooks in an `application.yml` next to the jar, or with `SPRING_APPLICATION_JSON`:

```yaml
vigil:
  webhooks:
    - url: https://hooks.slack.com/services/T000/B000/XXXX
      format: slack
    - url: https://discord.com/api/webhooks/123/abc
      format: discord
    - url: https://ops.example.com/hooks/vigil
      format: generic
```

```bash
SPRING_APPLICATION_JSON='{"vigil":{"webhooks":[{"url":"https://hooks.slack.com/services/T000/B000/XXXX","format":"slack"}]}}' \
  VIGIL_ADMIN_TOKEN=change-me java -jar vigil-0.1.0.jar
```

Slack and Discord get one line:

```
🔴 Shop is down: unexpected status 503
🟢 Shop is back up after 4m 12s
```

`generic` posts JSON:

```json
{
  "event": "recovered",
  "monitor": {"name": "Shop", "slug": "shop", "target": "https://shop.example.com"},
  "at": "2026-03-10T03:05:00Z",
  "message": "back up",
  "downtimeSeconds": 252,
  "text": "🟢 Shop is back up after 4m 12s"
}
```

`event` is `down` or `recovered`; `downtimeSeconds` is `null` for `down`.

A delivery that fails, or gets a 5xx or 429, is tried again after 10 seconds and once more after a minute. Vigil
refuses to start if a webhook URL isn't a full `http(s)://` URL, rather than failing at the first alert. Webhook
URLs are never written to the log in full, since the path is the secret.

## Badges

```markdown
![status](https://status.example.com/api/badge/shop.svg)
![uptime](https://status.example.com/api/badge/shop.svg?metric=uptime)
![custom label](https://status.example.com/api/badge/shop.svg?label=shop.example.com)
```

Badges only exist for public monitors; any other slug gets a grey "not found" badge. Uptime is truncated, not
rounded, so one missed check never shows as 100%. Badges may be cached for 60 seconds.

## Configuration

Set these in an `application.yml` next to the jar, as `--name=value` arguments, or with the environment variables
shown.

| Property | Env | Default |
|---|---|---|
| `vigil.admin-token` | `VIGIL_ADMIN_TOKEN` | Generated at startup and printed to the log |
| `vigil.status-page.title` | `VIGIL_TITLE` | `Service status` |
| `vigil.zone` | `VIGIL_ZONE` | `UTC`. Time zone the daily bars are cut in, e.g. `Asia/Jakarta` |
| `vigil.tick-seconds` | | 5. How often the scheduler looks for monitors that are due |
| `vigil.retention-days` | | 30. Raw results older than this are deleted hourly |
| `vigil.webhooks` | | None. See [Alerts](#alerts) |
| `server.port` | `SERVER_PORT` | 8080 |
| `spring.profiles.active` | `SPRING_PROFILES_ACTIVE` | `postgres` to use Postgres, `demo` for made-up data |

JVM options such as `-Xmx256m` can go in `JAVA_TOOL_OPTIONS`, which also works with the Docker image.

## Postgres

The `postgres` profile reads `VIGIL_DB_URL`, `VIGIL_DB_USER` and `VIGIL_DB_PASSWORD`:

```bash
SPRING_PROFILES_ACTIVE=postgres \
VIGIL_DB_URL=jdbc:postgresql://localhost:5432/vigil VIGIL_DB_USER=vigil VIGIL_DB_PASSWORD=secret \
VIGIL_ADMIN_TOKEN=change-me java -jar vigil-0.1.0.jar
```

Flyway creates the tables on first start. Tested with Postgres 17.

## Behind a reverse proxy

Vigil serves everything (the page, the API and the badges) from one port, at the root path. It can't run under a
sub-path like `/status/`; give it its own host name instead. Use HTTPS, since the admin token is sent with every
admin request. With nginx:

```nginx
server {
    listen 443 ssl;
    server_name status.example.com;
    # ssl_certificate ...;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
    }
}
```

With Caddy, `status.example.com { reverse_proxy 127.0.0.1:8080 }` is all it takes.

## API

Public:

| Method | Path | |
|---|---|---|
| GET | `/api/status` | Status page data: overall state, public monitors with 90 daily bars, incidents of the last 14 days |
| GET | `/api/status/{slug}` | One public monitor with its last 120 checks and its incidents of the last 90 days |
| GET | `/api/badge/{slug}.svg` | `?metric=status\|uptime`, `?label=` |

Admin, with `Authorization: Bearer <token>`:

| Method | Path | |
|---|---|---|
| GET | `/api/auth` | `{"ok": true}` if the token is right |
| GET | `/api/monitors` | All monitors, private and paused ones included |
| POST | `/api/monitors` | Create one. `201` with the monitor |
| GET | `/api/monitors/{id}` | Read one |
| PUT | `/api/monitors/{id}` | Update it. Takes the same body as create; numbers, `slug`, `publicVisible` and `enabled` left out keep their value, `expectedStatus` and `keyword` left out are cleared. A new target is checked on the next tick |
| DELETE | `/api/monitors/{id}` | Delete it with its history. `204` |
| POST | `/api/monitors/{id}/pause` | Stop checking it. Ends an open incident |
| POST | `/api/monitors/{id}/resume` | Start again from "pending"; checked on the next tick |
| POST | `/api/monitors/{id}/check` | Run the check now and record it. `409` if a check is already running |
| GET | `/api/monitors/{id}/results?limit=100` | Raw results, newest first, up to 1000 |
| GET | `/api/incidents` | The last 50 incidents |

A monitor looks like this:

```json
{
  "id": 1, "name": "Shop", "slug": "shop", "type": "HTTP", "target": "https://shop.example.com",
  "intervalSeconds": 60, "timeoutMs": 10000, "expectedStatus": null, "keyword": "Add to cart",
  "failureThreshold": 2, "publicVisible": true, "enabled": true,
  "state": "UP", "consecutiveFailures": 0, "lastCheckedAt": "2026-03-10T03:05:00Z", "lastMessage": "HTTP 200",
  "createdAt": "2026-03-01T09:00:00Z"
}
```

`state` is `UNKNOWN` (not checked yet), `UP`, `DOWN` or `PAUSED`. Errors come back as `{"error": "..."}`; invalid
input as `400 {"error": "invalid monitor", "fields": {"target": "..."}}`, and a missing or wrong token as `401`.

## How it works

```
CheckScheduler ──every tick──▶ due monitors ──virtual thread each──▶ Checker (HTTP / TCP)
                                                                        │
                                                                   CheckOutcome
                                                                        ▼
                         CheckRecorder (one transaction, monitor row locked): save the result, update the
                         day's summary, move UNKNOWN / UP / DOWN, open or close the incident
                                                                        │
                                                                 Alert, if it changed
                                                                        ▼
                                                    Notifiers (webhooks) after the commit
```

- A monitor that is being checked is never started again, even if its check runs past the next tick.
- Changing a monitor's target resets its failure count and checks it again on the next tick.
- Paused monitors can still be checked by hand; the result is stored but the state stays `PAUSED`.
- The 24-hour uptime and average response time come from raw results; 30 and 90 days from daily summaries.

## FAQ and limitations

**Does it check from more than one place?** No. Every check runs from the machine Vigil runs on, so a network
problem there looks like an outage of everything. Run it somewhere other than the services it watches.

**Can it alert by email or SMS?** Not directly. Point a `generic` webhook at something that can, or use Slack's or
Discord's own notifications.

**Does it warn before a TLS certificate expires?** Not yet. An expired or invalid certificate makes the check fail
with `TLS error: ...`.

**How many monitors can it handle?** Each check runs on its own virtual thread and does a few small queries, so
checking is cheap. The status page is computed on each request without a cache, so it is meant for tens of public
monitors, not thousands.

**Can I run two instances for redundancy?** Not against the same database; both would check every monitor.

**Is there more than one admin?** No, there is one token, and whoever has it can change everything.

**How does it compare?** [Uptime Kuma](https://github.com/louislam/uptime-kuma) has many more check types and
notification channels and a richer UI; [Gatus](https://github.com/TwiN/gatus) is configured entirely in YAML and has
a powerful condition language. Vigil is smaller than both: one jar, set up from a web page, with a status page,
badges and webhooks, and not much else.

## Development

```bash
cd backend && ./gradlew test     # 86 tests: checkers against local servers, the state machine, the API
cd frontend && npm test          # 30 tests: formatting, the API client, components and pages
cd frontend && npm run dev       # Vite on :5173, proxying /api to a backend on :8080
```

The backend tests use in-memory H2. To run them against Postgres instead, point them at an empty database they may
wipe:

```bash
docker run -d --name vigil-test-db -p 5432:5432 \
  -e POSTGRES_DB=vigil_test -e POSTGRES_USER=vigil -e POSTGRES_PASSWORD=vigil postgres:17-alpine
cd backend && ./gradlew test -PtestDbUrl=jdbc:postgresql://localhost:5432/vigil_test
```

`-PtestDbUser` and `-PtestDbPassword` default to `vigil`. CI runs the tests both ways.

The screenshots in `docs/` show the `demo` profile.

To release, bump the version in `backend/build.gradle.kts`, add a section to [CHANGELOG.md](CHANGELOG.md), and push
a `v<version>` tag. The release workflow attaches the jar to a GitHub release and pushes the image to ghcr.io.

## License

[MIT](LICENSE)
