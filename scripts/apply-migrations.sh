#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR/backend"

: "${PLATFORM_SQL_MIGRATION_ENABLED:=true}"
export PLATFORM_SQL_MIGRATION_ENABLED

echo "starting backend once to apply configured migrations..."
mvn spring-boot:run
