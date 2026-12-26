#!/usr/bin/env bash
set -euo pipefail
export PORT=18080
export SERVER_ADDRESS=127.0.0.1
export DATABASE_URL='jdbc:h2:mem:smoke;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1'
export FEED_ENABLED=false
java -jar target/portfolio-lab-1.0.0.jar > /tmp/aperture-smoke.log 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true' EXIT
base=http://127.0.0.1:18080
ready=false
for i in $(seq 1 60); do
  if curl -fsS "$base/actuator/health" >/dev/null 2>&1; then ready=true; break; fi
  if ! kill -0 "$pid" 2>/dev/null; then cat /tmp/aperture-smoke.log; exit 1; fi
  sleep 1
done
if [[ "$ready" != true ]]; then cat /tmp/aperture-smoke.log; exit 1; fi
curl -fsS "$base/" | grep -q 'Limit orders'
curl -fsS "$base/limit-orders.js" >/dev/null
curl -fsS "$base/limit-order-view.js" >/dev/null
curl -fsS "$base/api/portfolio?includeTransactions=false" | python3 -c 'import json,sys; assert json.load(sys.stdin)["cash"]>=0'
curl -fsS -H 'Content-Type: application/json' -d '{"id":"smoke-limit","symbol":"AAPL","side":"buy","quantity":1,"limitPrice":1}' "$base/api/limit-orders" | python3 -c 'import json,sys; assert json.load(sys.stdin)["status"]=="OPEN"'
curl -fsS -X POST "$base/api/limit-orders/smoke-limit/cancel" | python3 -c 'import json,sys; assert json.load(sys.stdin)["status"]=="CANCELLED"'
curl -fsS "$base/api/limit-orders/audit" | python3 -c 'import json,sys; assert json.load(sys.stdin)["reconciled"]'
echo 'Packaged application smoke checks passed'
