#!/usr/bin/env bash
# Adds a few example monitors through the admin API.
#   PANTAU_URL=http://localhost:8080 PANTAU_ADMIN_TOKEN=... ./deploy/seed.sh
set -euo pipefail
url="${PANTAU_URL:-http://localhost:8080}"
token="${PANTAU_ADMIN_TOKEN:?set PANTAU_ADMIN_TOKEN}"

add() {
  curl -fsS -X POST "$url/api/monitors" \
    -H "Authorization: Bearer $token" -H 'Content-Type: application/json' -d "$1" >/dev/null
  echo "added: $1"
}

add '{"name": "Website", "type": "HTTP", "target": "https://example.com", "keyword": "Example Domain"}'
add '{"name": "API health", "type": "HTTP", "target": "https://example.com/health", "expectedStatus": "200-299,404", "intervalSeconds": 30}'
add '{"name": "Database", "type": "TCP", "target": "db:5432", "publicVisible": false}'
