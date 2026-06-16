#!/usr/bin/env bash
set -euo pipefail

: "${BACKEND_URL:=http://localhost:8081}"
: "${FRONTEND_URL:=http://localhost}"

backend_status=$(curl -s -o /dev/null -w '%{http_code}' "$BACKEND_URL/api/platform/hot-rank?limit=1" || true)
frontend_status=$(curl -s -o /dev/null -w '%{http_code}' "$FRONTEND_URL" || true)

echo "backend: $backend_status $BACKEND_URL"
echo "frontend: $frontend_status $FRONTEND_URL"

if [ "$backend_status" = "000" ] || [ "$frontend_status" = "000" ]; then
  exit 1
fi
