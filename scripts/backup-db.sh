#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BACKUP_DIR="$ROOT_DIR/backup"
mkdir -p "$BACKUP_DIR"

: "${DB_USERNAME:=root}"
: "${DB_PASSWORD:=root}"
: "${DB_HOST:=localhost}"
: "${DB_PORT:=3306}"
: "${DB_NAME:=stock-bbs-db}"

FILE="$BACKUP_DIR/stock-bbs-$(date +%Y%m%d-%H%M%S).sql"
mysqldump -h"$DB_HOST" -P"$DB_PORT" -u"$DB_USERNAME" -p"$DB_PASSWORD" "$DB_NAME" > "$FILE"
echo "backup written: $FILE"
