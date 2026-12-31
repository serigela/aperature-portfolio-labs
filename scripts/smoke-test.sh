#!/usr/bin/env bash
set -euo pipefail
export PORT=18080
export SERVER_ADDRESS=127.0.0.1
export DATABASE_URL='jdbc:h2:mem:smoke;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1'
export FEED_ENABLED=false
export RECONCILIATION_ENABLED=false
export APERTURE_AUTH_ENABLED=false
export PROJECTION_WORKER_ENABLED=false
log=$(mktemp)
headers=$(mktemp)
java -jar target/portfolio-lab-1.0.0.jar > "$log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; rm -f "$log" "$headers"' EXIT
base=http://127.0.0.1:18080
ready=false
for i in $(seq 1 60); do
  if curl -fsS "$base/actuator/health" >/dev/null 2>&1; then ready=true; break; fi
  if ! kill -0 "$pid" 2>/dev/null; then cat "$log"; exit 1; fi
  sleep 1
done
if [[ "$ready" != true ]]; then cat "$log"; exit 1; fi
index=$(curl -fsS "$base/")
grep -q 'Limit orders' <<< "$index"
grep -q 'Operations' <<< "$index"
grep -q 'Event journal' <<< "$index"
curl -fsS "$base/event-journal.js" >/dev/null
curl -fsS "$base/operations-view.js" >/dev/null
curl -fsS "$base/api-client.js" >/dev/null
curl -fsS -D "$headers" "$base/api/operations/reconciliation" | python3 -c 'import json,sys; x=json.load(sys.stdin); assert x["observation"]["status"]=="DISABLED" and not x["stale"]'
grep -Eiq '^X-Request-Id: [0-9a-f-]{36}' "$headers"
grep -Eiq '^Cache-Control: no-store' "$headers"
grep -Eiq '^X-Content-Type-Options: nosniff' "$headers"
test "$(curl -sS -o /dev/null -w '%{http_code}' -X POST -H 'Origin: https://example.invalid' "$base/api/reset")" = 403
curl -fsS "$base/limit-orders.js" >/dev/null
curl -fsS "$base/limit-order-view.js" >/dev/null
curl -fsS "$base/api/portfolio?includeTransactions=false" | python3 -c 'import json,sys; assert json.load(sys.stdin)["cash"]>=0'
curl -fsS -H 'Content-Type: application/json' -d '{"id":"smoke-limit","symbol":"AAPL","side":"buy","quantity":1,"limitPrice":1}' "$base/api/limit-orders" | python3 -c 'import json,sys; assert json.load(sys.stdin)["status"]=="OPEN"'
curl -fsS -X POST "$base/api/limit-orders/smoke-limit/cancel" | python3 -c 'import json,sys; assert json.load(sys.stdin)["status"]=="CANCELLED"'
curl -fsS "$base/api/limit-orders/audit" | python3 -c 'import json,sys; assert json.load(sys.stdin)["reconciled"]'
curl -fsS "$base/api/events?limit=20" | python3 -c 'import json,sys; x=json.load(sys.stdin); e=[r for r in x["items"] if r["requestId"]=="smoke-limit"]; assert [r["type"] for r in e]==["LIMIT_SUBMITTED","LIMIT_CANCELLED"]'
curl -fsS "$base/api/events/recent?type=LIMIT_CANCELLED&limit=1" | python3 -c 'import json,sys; assert json.load(sys.stdin)["items"][0]["requestId"]=="smoke-limit"'
test "$(curl -sS -o /dev/null -w '%{http_code}' "$base/api/events?limit=201")" = 400
curl -fsS "$base/event-projection.js" >/dev/null
curl -fsS "$base/api/events/projection" | python3 -c 'import json,sys; x=json.load(sys.stdin); assert x["pendingCount"]>=2'
curl -fsS -X POST "$base/api/events/projection/advance?limit=200" | python3 -c 'import json,sys; assert json.load(sys.stdin)["processedInBatch"]>=2'
curl -fsS "$base/api/events/projection/audit" | python3 -c 'import json,sys; assert json.load(sys.stdin)["reconciled"]'
curl -fsS "$base/api/events/projection/inspection" | python3 -c 'import json,sys; x=json.load(sys.stdin); assert x["status"]["totals"]==x["audit"]["stored"] and x["audit"]["reconciled"] and not x["worker"]["enabled"]'
curl -fsS "$base/api/events/projection/worker" | python3 -c 'import json,sys; assert json.load(sys.stdin)["observation"]["outcome"]=="DISABLED"'
curl -fsS -H 'Content-Type: application/json' -d '{"id":"lookup-smoke","symbol":"AAPL","side":"buy","qty":1}' "$base/api/orders" > /dev/null
curl -fsS "$base/api/orders/execution?requestId=lookup-smoke" | python3 -c 'import json,sys; x=json.load(sys.stdin); assert x["id"]=="lookup-smoke" and x["status"]=="FILLED"'
test "$(curl -sS -o /dev/null -w '%{http_code}' "$base/api/orders/execution?requestId=absent")" = 404
curl -fsS -X POST "$base/api/events/projection/advance?limit=200" > /dev/null
curl -fsS -X POST "$base/api/events/projection/advance?limit=200" | python3 -c 'import json,sys; assert json.load(sys.stdin)["processedInBatch"]==0'
echo 'Packaged application smoke checks passed'
bash scripts/auth-smoke-test.sh

bash scripts/projection-worker-smoke-test.sh
