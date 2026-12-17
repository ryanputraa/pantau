# Changelog

All notable changes to Vigil are listed here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow
[Semantic Versioning](https://semver.org/).

## [Unreleased]

### Changed

- Renamed the project from pantau to Vigil: the repository is now `ryanputraa/vigil`, the jar `vigil-<version>.jar`,
  the image `ghcr.io/ryanputraa/vigil`, the Java package `io.github.ryanputraa.vigil`, the configuration prefix
  `vigil.*` and the environment variables `VIGIL_*` (`VIGIL_ADMIN_TOKEN`, `VIGIL_TITLE`, `VIGIL_ZONE`,
  `VIGIL_DB_URL`, `VIGIL_DB_USER`, `VIGIL_DB_PASSWORD`). The default H2 file is now `./data/vigil.mv.db`.

### Fixed

- The admin API could be reached without the token through a percent-encoded or `;`-parameterized path, such as
  `/api/%6Donitors` or `/api;x/monitors`. The token check now looks at the same decoded path Spring matches on.
- A check that was still running when a monitor's target was changed counted against the new target: it could
  send a "down" alert naming the new URL and delay its first check by a whole interval. Such a check is now
  dropped, and the new target is checked on the next tick.
- HTTP checks gave up connecting after 10 seconds even when the monitor's timeout was longer. Connecting now gets
  the monitor's whole timeout, as documented.
- Stopping Vigil while a check was running recorded that check as a failure ("interrupted"), which could count
  towards an outage and, with a failure threshold of 1, send a false "down" alert on every restart. Checks cut
  short by shutdown are no longer recorded.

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

[Unreleased]: https://github.com/ryanputraa/vigil/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/ryanputraa/vigil/releases/tag/v0.1.0
