#!/usr/bin/env bash
set -euo pipefail
export PORT=18081
export SERVER_ADDRESS=127.0.0.1
export DATABASE_URL='jdbc:h2:mem:auth_smoke;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1'
export FEED_ENABLED=false RECONCILIATION_ENABLED=false APERTURE_AUTH_ENABLED=true PROJECTION_WORKER_ENABLED=false
export APERTURE_OWNER_NAME=owner APERTURE_OBSERVER_NAME=observer
# Generate disposable credentials; never use a user's passwords or print these values.
APERTURE_OWNER_PASSWORD=$(python3 -c 'import secrets; print(secrets.token_hex(20))')
APERTURE_OBSERVER_PASSWORD=$(python3 -c 'import secrets; print(secrets.token_hex(20))')
export APERTURE_OWNER_PASSWORD APERTURE_OBSERVER_PASSWORD
temp=$(mktemp -d)
java -jar target/portfolio-lab-1.0.0.jar > "$temp/server.log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; rm -rf "$temp"' EXIT
base=http://127.0.0.1:18081
ready=false
for i in $(seq 1 60); do
  if curl -fsS --max-time 4 -u "owner:$APERTURE_OWNER_PASSWORD" "$base/actuator/health" >/dev/null 2>&1; then ready=true; break; fi
  if ! kill -0 "$pid" 2>/dev/null; then cat "$temp/server.log"; exit 1; fi
  sleep 1
done
if [[ "$ready" != true ]]; then cat "$temp/server.log"; exit 1; fi
test "$(curl -sS -o /dev/null -w '%{http_code}' "$base/api/portfolio")" = 401
test "$(curl -sS -o /dev/null -w '%{http_code}' -H 'Host: rebound.invalid' "$base/")" = 403
owner_token=$(curl -fsS -u "owner:$APERTURE_OWNER_PASSWORD" -c "$temp/owner.cookies" "$base/api/session" |
  python3 -c 'import sys,json; x=json.load(sys.stdin); assert x["role"]=="OWNER" and x["canMutate"] and x["csrfHeader"]=="X-CSRF-TOKEN"; print(x["csrfToken"])')
observer_token=$(curl -fsS -u "observer:$APERTURE_OBSERVER_PASSWORD" -c "$temp/observer.cookies" "$base/api/session" |
  python3 -c 'import sys,json; x=json.load(sys.stdin); assert x["role"]=="OBSERVER" and not x["canMutate"]; print(x["csrfToken"])')
test "$(curl -sS -o /dev/null -w '%{http_code}' -b "$temp/owner.cookies" "$base/api/portfolio")" = 401
test "$(curl -sS -o /dev/null -w '%{http_code}' -u "owner:$APERTURE_OWNER_PASSWORD" -X POST -H 'X-Confirm-Reset: RESET-DEMO' "$base/api/reset")" = 403
test "$(curl -sS -o /dev/null -w '%{http_code}' -u "observer:$APERTURE_OBSERVER_PASSWORD" -b "$temp/observer.cookies" -H "X-CSRF-TOKEN: $observer_token" -X POST -H 'X-Confirm-Reset: RESET-DEMO' "$base/api/reset")" = 403
curl -fsS -u "observer:$APERTURE_OBSERVER_PASSWORD" -b "$temp/observer.cookies" -H "X-CSRF-TOKEN: $observer_token" -H 'Content-Type: application/json' -d '{"weights":{}}' "$base/api/rebalance/preview" >/dev/null
curl -fsS -u "owner:$APERTURE_OWNER_PASSWORD" -b "$temp/owner.cookies" -H "X-CSRF-TOKEN: $owner_token" -H 'Content-Type: application/json' -d '{"id":"auth-smoke","symbol":"AAPL","side":"buy","qty":1}' "$base/api/orders" |
  python3 -c 'import json,sys; assert json.load(sys.stdin)["status"]=="FILLED"'
curl -fsS -u "observer:$APERTURE_OBSERVER_PASSWORD" "$base/api/audit" |
  python3 -c 'import json,sys; assert json.load(sys.stdin)["reconciled"]'
test "$(curl -sS -o /dev/null -w '%{http_code}' "$base/api/orders/execution?requestId=auth-smoke")" = 401
curl -fsS -u "observer:$APERTURE_OBSERVER_PASSWORD" "$base/api/orders/execution?requestId=auth-smoke" |
  python3 -c 'import json,sys; assert json.load(sys.stdin)["status"]=="FILLED"'
test "$(curl -sS -o /dev/null -w '%{http_code}' -u "observer:$APERTURE_OBSERVER_PASSWORD" -b "$temp/observer.cookies" -H "X-CSRF-TOKEN: $observer_token" -X POST "$base/api/events/projection/advance")" = 403
echo 'Packaged authenticated owner/observer smoke checks passed' 
