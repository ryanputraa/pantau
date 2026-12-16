# Changelog

All notable changes to pantau are listed here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow
[Semantic Versioning](https://semver.org/).

## [0.1.0] - 2026-12-16

First release.

### Added

- HTTP(S) checks with expected status codes and ranges, an optional "body must contain" keyword, redirects
  followed and one timeout for the whole exchange.
- TCP port checks, IPv6 included.
- A failure threshold, so a monitor only goes down after several failures in a row, and incidents that open
  and close with it. Pausing a monitor ends its open incident.
- A public status page with 90-day uptime bars, 24h / 30d / 90d uptime, a response-time chart and recent
  incidents, in light and dark mode and on phones.
- Webhook alerts for Slack, Discord and generic JSON, retried on failure.
- SVG badges for current state and 30-day uptime.
- A token-guarded admin page and REST API for monitors and incidents.
- H2 by default, Postgres with the `postgres` profile, schema managed by Flyway.
- Raw results pruned after 30 days; daily summaries kept for the uptime bars.
- A `demo` profile with made-up monitors and history.
- Docker image, docker compose file with Postgres, and a release workflow.

[0.1.0]: https://github.com/ryanputraa/pantau/releases/tag/v0.1.0
