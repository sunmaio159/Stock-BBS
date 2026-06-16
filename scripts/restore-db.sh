#!/usr/bin/env bash
set -euo pipefail

if [ $# -lt 1 ]; then
  echo "usage: scripts/restore-db.sh <backup.sql>" >&2
  exit 1
fi

: "${DB_USERNAME:=root}"
: "${DB_PASSWORD:=root}"
: "${DB_HOST:=localhost}"
: "${DB_PORT:=3306}"
: "${DB_NAME:=stock-bbs-db}"

mysql -h"$DB_HOST" -P"$DB_PORT" -u"$DB_USERNAME" -p"$DB_PASSWORD" "$DB_NAME" < "$1"
echo "restore completed from: $1"
