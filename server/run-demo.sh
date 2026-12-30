#!/usr/bin/env bash
# Runs a disposable database. Stop with Ctrl+C to discard this session.
set -euo pipefail
cd "$(dirname "$0")"
engine="${CONTAINER_ENGINE:-podman}"
export POSTGRES_PASSWORD="$(openssl rand -hex 24)"
db="$("$engine" run -d --rm -p 127.0.0.1::5432 -e POSTGRES_PASSWORD \
    -e POSTGRES_DB=twomornings docker.io/library/postgres:18)"
trap '"$engine" stop --time 3 "$db" >/dev/null' EXIT
for attempt in {1..40}; do
    if "$engine" exec "$db" pg_isready -q -h 127.0.0.1 -U postgres -d twomornings; then
        break
    fi
    sleep 1
done
"$engine" exec "$db" pg_isready -h 127.0.0.1 -U postgres -d twomornings
export TM_DB_URL="jdbc:postgresql://$("$engine" port "$db" 5432/tcp)/twomornings"
export TM_DB_USER=postgres TM_DB_PASSWORD="$POSTGRES_PASSWORD" TM_DEMO=true
unset POSTGRES_PASSWORD
../gradlew -p . run
