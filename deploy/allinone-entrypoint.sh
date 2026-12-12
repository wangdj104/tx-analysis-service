#!/usr/bin/env bash
set -Eeuo pipefail

role="${1:-}"
shift || true

case "$role" in
  db)
    mkdir -p /var/lib/mysql /var/run/mysqld
    chown -R mysql:mysql /var/lib/mysql /var/run/mysqld
    exec /usr/local/bin/docker-entrypoint.sh mysqld \
      --character-set-server=utf8mb4 \
      --collation-server=utf8mb4_unicode_ci \
      "$@"
    ;;
  api)
    mkdir -p /app/log /app/uploads
    chown -R appuser:appuser /app/log /app/uploads
    exec gosu appuser java -XX:MaxRAMPercentage=75.0 -jar /app/app.jar "$@"
    ;;
  web)
    rm -f /etc/nginx/sites-enabled/default
    exec nginx -g 'daemon off;' "$@"
    ;;
  *)
    echo "Usage: $0 {db|api|web} [extra args...]" >&2
    exit 1
    ;;
esac
