# Local operations runbook

Aperture is a synthetic single-account teaching service. Do not expose it publicly, attach a brokerage, or provide real client data.

## Observe the service

Start locally using the README instructions. Open Operations in the browser, or use:

```bash
curl -i http://127.0.0.1:8080/api/operations/reconciliation
curl http://127.0.0.1:8080/actuator/health
curl http://127.0.0.1:8080/actuator/metrics/aperture.reconciliation.duration
curl 'http://127.0.0.1:8080/actuator/metrics/aperture.reconciliation.duration?tag=outcome:PASS'
```

The timer is registered after a completed scheduled attempt and uses only fixed outcome tags. Its count and total time are process-local measurements, not historical trading records or performance guarantees. No real benchmark results are claimed. HTTP request timings are available through Actuator's existing Spring MVC metrics.

| State | Meaning | Next action |
|---|---|---|
| NOT_RUN | Startup or committed demo reset | Wait one configured interval |
| PASS | Both ledger and conditional-order checks agree at the captured version | Refresh after another period; no current-state guarantee |
| MISMATCH | At least one completed check disagrees | Run detailed ledger and conditional-order reports; investigate; do not repair automatically |
| CAPACITY | More than the replay budget or retained-order budget | Use a fresh isolated demonstration database or design a bounded checkpoint mechanism |
| ERROR | Check could not complete | Inspect local logs and database health |
| DISABLED | Periodic checks explicitly disabled | Enable only if appropriate for the exercise |
| stale flag | Last attempt beyond twice the interval | Investigate scheduling and lock contention; do not treat a stale PASS as current |

Set `RECONCILIATION_ENABLED=false` to disable the scheduled checks or `RECONCILIATION_MS=10000` to shorten the interval (allowed 10,000–3,600,000 ms). The default is 60,000 ms. Attempts use the existing account-row lock, capped at 25,000 fills and 25,000 conditional orders; periodic replay adds database/CPU work and is deliberately not a separate distributed service. Results are not persisted.

## Study lab: reproduce observation semantics

1. Use a fresh test database and pause the synthetic feed. Wait until the monitor reports PASS.
2. Place a simulated limit order below the current buy mark, cancel it, and wait for a new check. Verify order totals and no new market fill.
3. Call `/api/audit` and `/api/limit-orders/audit`; compare them with the latest cached observation's tick and sequence. These separate manual queries may capture different versions.
4. Intentionally alter cash only in an **isolated disposable test database**, as the integration test does; wait for MISMATCH. Observe that the monitor never repairs the mismatch.
5. Perform the explicitly confirmed demo reset. Verify NOT_RUN until the next completed check. Do not use this exercise on shared or valuable databases.
6. Compare request IDs on two HTTP requests and the timer's count by outcome. Explain why correlation IDs differ even when retrying one idempotent order.

For a future production design, separate liveness from financial integrity, add authentication and tenancy, dedicated bounded background scheduling, checkpoint-based reconciliation, alert routing, persistent audit evidence and appropriate rate limits.
