# pantau

A small, self-hosted uptime monitor with a public status page. One jar, one port, no external services.

*Pantau* is Indonesian for "keep an eye on".

- **HTTP(S) and TCP checks** with per-monitor interval, timeout, expected status codes and an optional
  "body must contain" keyword.
- **No flapping alerts.** A monitor goes down only after N failures in a row (2 by default), and the
  first good check closes the incident.
- **Public status page** with a 90-day uptime bar per service, 24h / 30d / 90d uptime, response-time
  chart and an incident history. Light and dark mode.
- **Webhook alerts** for Slack, Discord or any endpoint that takes JSON.
- **README badges** for current state or 30-day uptime.
- **Admin page and REST API** guarded by a bearer token.
- H2 out of the box, Postgres with one setting. Raw results are pruned after 30 days; daily summaries
  are kept so the 90-day bars survive.

```
Spring Boot 3.5 · Java 21 (virtual threads) · Flyway · Vue 3 + TypeScript + Vite
```

## Run it

With Docker:

```bash
docker build -t pantau .
docker run -d -p 8080:8080 -v pantau-data:/app/data -e PANTAU_ADMIN_TOKEN=change-me pantau
```

With Postgres, use [`deploy/docker-compose.yml`](deploy/docker-compose.yml):

```bash
cd deploy
PANTAU_ADMIN_TOKEN=change-me docker compose up -d
```

From source (Java 21 and Node 22):

```bash
cd frontend && npm ci && npm run build   # writes into backend/src/main/resources/static
cd ../backend && ./gradlew bootJar
PANTAU_ADMIN_TOKEN=change-me java -jar build/libs/pantau-0.1.0.jar
```

Then open:

- `http://localhost:8080/` for the status page
- `http://localhost:8080/admin` to add monitors (sign in with the token)

If you don't set `PANTAU_ADMIN_TOKEN`, pantau makes one at startup and prints it to the log.

## Adding monitors

From the admin page, or with the API:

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
| `name` | required | Shown on the status page |
| `type` | required | `HTTP` or `TCP` |
| `target` | required | Full `http(s)://` URL, or `host:port` (`[::1]:6379` for IPv6) |
| `slug` | from the name | Used in `/m/<slug>` and badge URLs |
| `intervalSeconds` | 60 | 10 to 86400 |
| `timeoutMs` | 10000 | 100 to 60000 |
| `expectedStatus` | `200-399` | HTTP only. Codes and ranges, e.g. `200-299,404` |
| `keyword` | none | HTTP only. Up only if the body contains this text |
| `failureThreshold` | 2 | Failures in a row before it counts as down |
| `publicVisible` | true | Hide internal services from the status page |

Redirects are followed. Only the first 1 MB of a body is searched for the keyword.

## Alerts

Add webhooks in `application.yml` (or `SPRING_APPLICATION_JSON`):

```yaml
pantau:
  webhooks:
    - url: https://hooks.slack.com/services/T000/B000/XXXX
      format: slack
    - url: https://discord.com/api/webhooks/123/abc
      format: discord
    - url: https://ops.example.com/hooks/pantau
      format: generic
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

Webhook URLs are never written to the log in full, since the path is the secret.

## Badges

```markdown
![status](https://status.example.com/api/badge/shop.svg)
![uptime](https://status.example.com/api/badge/shop.svg?metric=uptime)
![custom label](https://status.example.com/api/badge/shop.svg?label=shop.example.com)
```

Badges only exist for public monitors. Uptime is truncated, not rounded, so one missed check never
shows as 100%.

## API

Public:

| Method | Path | |
|---|---|---|
| GET | `/api/status` | Status page data: overall state, monitors with 90 daily bars, recent incidents |
| GET | `/api/status/{slug}` | One monitor with its last 120 checks and incidents |
| GET | `/api/badge/{slug}.svg` | `?metric=status\|uptime`, `?label=` |

Admin (`Authorization: Bearer <token>`):

| Method | Path | |
|---|---|---|
| GET, POST | `/api/monitors` | List, create |
| GET, PUT, DELETE | `/api/monitors/{id}` | Read, replace, delete with its history |
| POST | `/api/monitors/{id}/pause`, `/resume` | |
| POST | `/api/monitors/{id}/check` | Run the check now and record it |
| GET | `/api/monitors/{id}/results?limit=100` | Raw results, newest first |
| GET | `/api/incidents` | Last 50 incidents |

Validation errors come back as `400 {"error": "invalid monitor", "fields": {"target": "..."}}`.

## Configuration

| Property | Env | Default |
|---|---|---|
| `pantau.admin-token` | `PANTAU_ADMIN_TOKEN` | generated at startup |
| `pantau.status-page.title` | `PANTAU_TITLE` | `Service status` |
| `pantau.zone` | `PANTAU_ZONE` | `UTC`. Time zone the daily bars are cut in, e.g. `Asia/Jakarta` |
| `pantau.tick-seconds` | | 5. How often the scheduler looks for due monitors |
| `pantau.retention-days` | | 30. Raw results older than this are deleted hourly |
| `pantau.webhooks` | | none |

The `postgres` profile reads `PANTAU_DB_URL`, `PANTAU_DB_USER` and `PANTAU_DB_PASSWORD`.

## How it works

```
CheckScheduler ──every tick──▶ due monitors ──virtual thread each──▶ Checker (HTTP / TCP)
                                                                        │
                                                                   CheckOutcome
                                                                        ▼
                         CheckRecorder (one transaction): save result, update the day's summary,
                         move UNKNOWN / UP / DOWN, open or close the incident
                                                                        │
                                                                 Alert, if it changed
                                                                        ▼
                                                    Notifiers (webhooks) after the commit
```

- A monitor that's already being checked is never started twice, even if a check runs past the next tick.
- Changing a monitor's target resets its failure count and checks it again on the next tick.
- Paused monitors can still be checked by hand; the result is stored but the state stays `PAUSED`.

## Development

```bash
cd backend && ./gradlew test     # 64 tests: checkers against local servers, the state machine, the API
cd frontend && npm test          # 15 tests: formatting, API client, components
cd frontend && npm run dev       # Vite on :5173, proxying /api to :8080
```

## License

MIT
