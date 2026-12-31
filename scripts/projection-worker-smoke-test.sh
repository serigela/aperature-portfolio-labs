#!/usr/bin/env bash
set -euo pipefail
export PORT=18082 SERVER_ADDRESS=127.0.0.1
export DATABASE_URL='jdbc:h2:mem:projection_worker_smoke;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1'
export FEED_ENABLED=false RECONCILIATION_ENABLED=false APERTURE_AUTH_ENABLED=false
export PROJECTION_WORKER_ENABLED=true PROJECTION_WORKER_MS=1000 PROJECTION_WORKER_BATCH=2
log=$(mktemp)
java -jar target/portfolio-lab-1.0.0.jar > "$log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; rm -f "$log"' EXIT
base=http://127.0.0.1:18082
ready=false
for i in $(seq 1 60); do
  if curl -fsS --max-time 4 "$base/actuator/health" >/dev/null 2>&1; then ready=true; break; fi
  if ! kill -0 "$pid" 2>/dev/null; then cat "$log"; exit 1; fi
  sleep 1
done
if [[ "$ready" != true ]]; then cat "$log"; exit 1; fi
for i in 1 2 3; do
  curl -fsS --max-time 5 -H 'Content-Type: application/json'     -d "{\"id\":\"worker-smoke-$i\",\"symbol\":\"AAPL\",\"side\":\"buy\",\"qty\":1}" "$base/api/orders" >/dev/null
done
caught_up=false
for i in $(seq 1 25); do
  if curl -fsS --max-time 4 "$base/api/events/projection/inspection" | python3 -c '
import sys,json
x=json.load(sys.stdin)
assert x["worker"]["enabled"] and x["worker"]["batchSize"]==2
assert x["status"]["pendingCount"]==0 and x["status"]["totals"]["buyFills"]==3
assert x["audit"]["reconciled"]
' 2>/dev/null; then caught_up=true; break; fi
  sleep 1
done
if [[ "$caught_up" != true ]]; then cat "$log"; exit 1; fi
echo 'Packaged scheduled projection worker caught up without manual advance'
