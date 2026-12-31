# API contract

All values representing USD are integer cents. All timestamps are epoch milliseconds. Shares are positive whole numbers up to 100,000 per order. An order consists of an ID (1–80 alphanumeric/underscore/hyphen characters), valid symbol, lowercase buy/sell, integer quantity, and optional expectedPrice in cents.

## Orders

```json
{"id":"order-0a1","symbol":"AAPL","side":"buy","qty":2,"expectedPrice":19542}
```

A successful response includes id, symbol, qty, price, side, time, realized, total, status and sequence. Success is HTTP 200 for new or previously executed identical commands.

| Condition | Response | Recovery |
|---|---|---|
| Unknown symbol, invalid qty, insufficient funds, overselling | 400 | Correct the request |
| Expected price differs from current quote | 409 | Refresh ticket and explicitly retry |
| Same order ID used for different economic request | 409 | Use a new ID only for a new intent |
| Response lost after successful commit | Retry same ID | Server returns original fill |
| DB/network unavailable | 5xx or transport error | Retry same ID after checking status |

The optional expected price is not a limit order; it protects a displayed quote against staleness. Retry comparison uses symbol, side and quantity because expectedPrice is a transient quote precondition.

## Portfolio

GET /api/portfolio includes cash, realized, seq, tick, running, volatility, positions ({symbol: {qty,cost}}), quotes, previous (reference marks), transactions, history and returns. Server obtains the account lock during the read to assemble a consistent snapshot.

GET /api/risk returns equity, exposure, unrealized, realized, cashWeight, largestPositionWeight, tickVolatility, maxDrawdown, historicalVar95, observations and sectorExposure. Fraction values are decimal ratios, e.g. 0.02 means 2%. VaR is empirical lower-tail loss over retained tick returns, not a daily dollar estimate.

GET /api/audit returns reconciled, ledgerCash, storedCash, ledgerRealized, storedRealized, fillCount and discrepancies.

PUT /api/feed accepts a partial body such as {"running":false} or {"volatility":3}. Supported volatility multipliers are 0.5, 1 and 3.

POST /api/reset requires header X-Confirm-Reset: RESET-DEMO, and deletes all simulated ledger/position/history data and reseeds the paper account. No real assets are affected.

## Bounded ledger query

GET /api/ledger?limit=50&beforeSeq=100&symbol=AAPL&side=buy returns {items,nextBeforeSeq}. The cursor is exclusive and results are ordered by sequence descending. Omit the cursor for the newest page, follow nextBeforeSeq until null. The limit is 1–200. Symbol and side filters are optional and must stay constant across pages. A new fill does not shift an existing older cursor; a demo reset invalidates cursors. The existing portfolio response still includes the complete ledger for backwards compatibility.

## Stress scenario

POST /api/risk/stress with JSON:

```json
{"defaultBps":-1000,"sectorShocks":{"Technology":-2000}}
```

The named held sector receives its override; other exposures use the default. 100 basis points = one percentage point. Allowed shocks range from −10,000 through +10,000 basis points. Cash is unchanged. The response contains equityBefore, equityAfter, pnl and sectorPnl in integer cents. This is a read-only what-if calculation, not an actual trade or forecast.

### Compact portfolio snapshots
Pass `includeTransactions=false` on GET /api/portfolio, PUT /api/feed, or POST /api/reset to omit ledger rows from the response. Default behavior remains compatible. The terminal now uses compact snapshots and separately requests `/api/ledger` pages. CSV downloads contain the currently loaded filtered rows; load older pages before exporting if needed.

## Bootstrap risk projection

`GET /api/risk/projection?horizonTicks=10&paths=2000&seed=42`

Parameters default to the values shown above. Horizon is 1–30 ticks, paths 100–10,000, and seed 0–2,147,483,647 inclusive (integers). At least 20 retained tick returns are required; invalid settings or insufficient sample return HTTP 400. Successful responses contain:

- `asOfTick`: captured simulation tick, not a wall-clock timestamp.
- `equityCents`: marked equity at capture, in integer USD cents.
- `distribution`: horizonTicks, paths, seed, observations, p05, median, p95, probabilityLoss, var95, expectedShortfall95. Risk outputs are dimensionless fractions, not currency.

The response reflects a single captured snapshot. Repeating the same settings on an unchanged sample produces an identical distribution; a new tick can change it. There is no order execution, balance modification, or persistence of scenario results. The model uses up to 300 historical synthetic account returns, not instrument predictions.

## Cost basis comparison

`GET /api/accounting/comparison` returns a consistent captured snapshot:

- `asOfTick`, `asOfSeq`: synthetic market tick and last stored execution sequence.
- `balancesMatch`, `discrepancies`: checks replayed average-cost positions, cash, realized P&L and fill count against stored account state. Use `/api/audit` for the full per-fill reconciliation.
- `accounting`: cash, equity, fillCount, averageCost and fifo totals, and rows for each historically traded symbol, including closed positions. Totals fields are basis, realized, unrealized and totalPnl, all integer USD cents.
- Each row contains symbol, quantity, marketValue, averageCost, fifo, openLotCount and openLots. Each open lot contains buySeq, quantity and price in cents; openLots previews the first 100 remaining FIFO lots per symbol, while totals include every lot.

The database lock is held only during the bounded read, not the replay. A ledger larger than 25,000 fills returns HTTP 400 rather than loading or calculating unbounded data. No writes, tax calculations, order-policy changes or actual brokerage data are involved.

## Performance analytics and streaming

`GET /api/performance` returns a read-only snapshot report: asOfTick, asOfSeq, equityCents, returns (compounded return, mean, volatility, downside deviation, Sharpe, Sortino, positive frequency, historical expected shortfall), rolling windows, drawdown and instrument/sector concentration. All rates are decimal fractions in synthetic tick units, not annualized. Incomplete windows and undefined ratios return null. Concentration includes cash. See [financial mathematics](FINANCIAL_MATH.md) for conventions. In the terminal, refresh the Performance report after trades or ticks.

`GET /api/stream` produces `text/event-stream`. Every approximately 2.5 seconds, the server broadcasts a named snapshot event carrying the same compact state as `GET /api/portfolio?includeTransactions=false`. No ledger history or order commands are streamed. One consistent sample is captured for all connected clients and the account lock is released before network writes. At most 32 subscribers are admitted (HTTP 503 at capacity); emitters expire after 120 seconds and native EventSource reconnects. Slow consumers may miss intermediate snapshots: this is a best-effort latest-state feed, **not** a durable event or execution log.

The browser initially uses REST, switches to streaming after a valid event, and polls on errors or when no valid event is received for 7.5 seconds. It closes and reopens the stream around mutations so buffered pre-command snapshots cannot overwrite command results. Orders and reset continue through the existing server-validated REST endpoints.

The simulator remains local-only, single-account and educational. Do not expose the unauthenticated stream or trading API to a public network. Production deployment would require authenticated tenant-scoped streams, rate limiting, monitoring, reverse-proxy timeouts and durable event delivery where appropriate.

## Read-only order review

`GET /api/orders/preview?symbol=AAPL&side=buy&qty=2` captures the current account, position and synthetic mark atomically, then computes the proposed effect using the **same integer-cent average-cost transition as execution**. Response fields: asOfTick, asOfSeq, symbol, side, quantity, result. The result includes quoteCents, cashBefore, quantityBefore, equityCents, maximumQuantity, notionalCents, eligible, reason and impact. Eligible impact includes cashAfter, quantityAfter, basisAfter, realizedPnl, cashWeightAfter, positionWeightAfter, sectorWeightAfter and warnings. All money is cents; weights are decimal fractions. A proposal exceeding cash, inventory or quantity bounds returns eligible=false and no impact; an invalid symbol, missing/malformed parameter or arithmetic overflow returns HTTP 400. The whole-share quantity cap is 100,000.

Warnings (position above 25%, sector above 50%, cash below 5%) are illustrative diagnostics, not new execution restrictions or investment recommendations. Preview is read-only and does not reserve cash, inventory, or price. The ticket can review the current impact and use the reviewed price as the expectedPrice in its subsequent POST. If ticks or ledger sequence change, the review is labeled stale. Actual execution always rechecks cash, holdings, price and idempotency. The existing order API remains compatible. An acknowledged fill closes the ticket even if a subsequent snapshot refresh fails; if a POST response is lost, retry the same unchanged request ID rather than creating a new order.

## Complete execution reporting and CSV

`GET /api/executions/report?symbol=AAPL&side=sell&fromSeq=7&toSeq=20` filters the immutable execution ledger by optional instrument, side and inclusive positive sequence bounds. Missing bounds include all matching fills. The database captures a consistent account and filtered ledger sample; more than 25,000 matching fills returns HTTP 400 with a request to narrow filters. Nonmatching fills do not count toward the cap.

Response includes asOfTick, asOfSeq, equityCents, filter, and report with totals and symbols. Totals include execution/buy/sell counts, buy/sell/gross notional, netCashFlow (sell proceeds minus buy outlay), realizedPnl, profitable/losing/flat sale counts, and profitableSellFrequency (null if no sells). Each symbol includes bought/sold shares and weighted average execution price per side (notional divided by shares, rounded half-up to cents; null if no executions). These are fill-level historical summaries, not position returns. Seed fills are included if they match. Gross notional and net cash flow are not P&L.

`GET /api/executions/export` accepts the same filters and returns an attachment named aperture-executions.csv containing **all matching fills**, ascending by sequence, independent of browser pagination. Currency columns explicitly use integer cents, timestamps are UTC ISO-8601, and text cells are CSV escaped; formula-like text fields have a leading apostrophe added for spreadsheet safety. The export and calculated report each capture a separate current snapshot, so results can differ if trades occur between requests. Both are read-only; the demo reset invalidates sequence ranges. The old loaded-row export remains available for comparison.

## Matched benchmark analytics

`GET /api/benchmark` returns symbol (synthetic SPY), asOfTick, asOfSeq, metrics and normalized points. V3 adds a separate benchmark_tick table without editing applied migrations or deleting account history. Each new simulated tick writes the actual SPY return from its old and new synthetic marks in the same transaction as the account tick; joins are on tick, retention is 300 observations, and reset clears both histories. Existing pre-V3 observations are not fabricated or backfilled. Only the matched retained suffix is analyzed; missing pairs inside that suffix are rejected rather than silently treating gaps as consecutive periods.

Metrics: portfolioCumulative and benchmarkCumulative compound returns over exactly the same matched ticks. excessReturn is their arithmetic difference; relativeWealthReturn is the ratio of compounded wealth multipliers minus one. meanActiveReturn averages portfolio minus benchmark returns. trackingError is the sample standard deviation of active tick returns, informationRatio is mean active return divided by tracking error. beta = covariance(portfolio, benchmark) / variance(benchmark); correlation uses both standard deviations; alpha is mean portfolio return minus beta times mean benchmark return (zero risk-free proxy). Undefined estimates are null, including zero denominators and fewer than two observations for variance-based metrics. No annualization is performed. Points start at 100 at the tick immediately before the first matched return, then compound each series. Existing quote and portfolio APIs are unchanged.

This is a synthetic SPY proxy inside the educational simulator, not a real market benchmark; changes to historical holdings and the simulation's assumptions limit interpretation. The Benchmark workspace shows sample length and snapshot tick and can be explicitly refreshed.

## Persistent simulated limit orders

`POST /api/limit-orders` accepts {"id":"unique-request","symbol":"AAPL","side":"buy","quantity":2,"limitPrice":19000}. Limit price is integer cents (1 through 1,000,000,000,000); quantity is 1–100,000 whole shares. The request ID is shared with market execution IDs; retries with identical payload return the same order, including terminal state. Reusing a market or conditional ID for another intent returns 409. IDs are retained until explicit demo reset.

An accepted request starts OPEN. On each active synthetic tick the engine examines at most 200 open orders by submission sequence, executes eligible buys at or below limit and sells at or above limit at the actual synthetic mark, and writes the ordinary execution fill and FILLED status atomically. No partial execution or liquidity model; each eligible order rechecks actual cash/inventory and is REJECTED if invalid. No cash/inventory reservation. Paused ticks do not match. Terminal statuses FILLED, CANCELLED, REJECTED cannot be reopened. At most 25,000 retained orders; capacity exhaustion rejects new orders rather than deleting records.

`GET /api/limit-orders?status=OPEN&beforeSeq=50&limit=50` uses exclusive descending order sequence cursor, 1–200 rows. `GET /api/limit-orders/{id}` looks up one request. `POST /api/limit-orders/{id}/cancel` cancels only OPEN orders; repeating a cancellation returns CANCELLED, attempting to cancel other terminal states returns 409. `GET /api/limit-orders/audit` independently checks lifecycle counters and fill links, price limits, quantities and sides against the immutable execution ledger; at most 100 mismatch messages are returned with total mismatchCount. The normal ledger audit still validates accounting. Reset deletes conditional order history with the rest of the simulated account.

This is a local educational conditional-order simulator, not a real exchange, broker, limit order book with liquidity/time priority across market participants, or production trading system.


## Target allocation preview

POST /api/rebalance/preview accepts {"weights":{"SPY":5000,"TLT":2500}}. Weights are integer basis points (100 bps = 1%). Only supported instrument symbols are accepted, each from 0 to 10000; the sum must not exceed 10000. Omitted symbols target zero, and remaining weight targets cash. Empty weights means 100% cash.

The read-only response captures one consistent account lock snapshot (tick, seq, equity, currentCash, projectedCash, cashTargetBps, buyNotional, sellNotional, turnover, driftBeforeBps, driftAfterBps, rows). Each row contains mark in cents, held and projected whole shares, signed share delta, target/current/projected weight in basis points and current/projected market value in cents.

- Projected shares = floor(equity × targetBps / (10000 × mark)), using integer arithmetic.
- Projected cash = equity minus projected asset values; rounding can leave extra cash. At frozen marks, projected cash equals current cash plus sells minus buys.
- Gross turnover = (buy notional + sell notional) / equity (fraction, not basis points).
- Drift = half the sum of absolute deviations from targets across assets **and cash**, expressed in basis points.
- Preview has no ledger side effects, is not an execution instruction and does not reserve funds. It assumes fixed marks, whole shares, no fees/slippage and ignores outstanding conditional orders. Quantities are indicative; large deltas may require multiple orders due to application limits.
- HTTP 400 for invalid targets or unusable snapshot; response uses Cache-Control: no-store. UI identifies historical previews when the observed tick or ledger sequence changes.

Learning workflow: open Rebalance planner, enter fictional target percentages that total at most 100%, preview the projected allocations, and compare cash and drift. Change a target and recompute. Run ledger reconciliation afterward to confirm that previewing never changes balances or trades.

## Local operations diagnostics

`GET /api/operations/reconciliation` returns the latest in-memory scheduled observation without querying the database. `observation.status` is NOT_RUN, DISABLED, PASS, MISMATCH, CAPACITY or ERROR. `observation.completedAtMs` is the completion time in Unix milliseconds (null before any attempt). `observation.check` is null for disabled, not-run or failed attempts; otherwise it contains asOfTick, asOfSeq, outcome, fillCount, orderCount, ledgerReconciled and ordersReconciled. CAPACITY means at least one full check exceeded the 25,000-record replay budget; the counts and verdicts are null, not zero or successful.

Both completed checks use one consistent account lock and never mutate the account. `observedAtMs` is server response time; `staleAfterMs` is twice the configured interval, and `stale` indicates the latest observation is older than that window. The result is historical, not a guarantee of current balances. A successful demo reset invalidates the cached result after commit; the next scheduled check creates a fresh observation.

API responses carry `Cache-Control: no-store` and a server-generated `X-Request-Id` (distinct from caller-provided idempotency IDs). Browser mutations carrying a cross-origin Origin or cross-site/same-site Fetch Metadata are rejected with 403. Same-origin browser requests and local CLI requests with no Origin remain supported. These guards are not account authentication or a complete production security boundary.

## Local session and authorization

GET /api/session returns mode (DEMO or LOCAL_AUTH), username (null in demo), role (DEMO, OWNER, OBSERVER), canMutate, canInspectActuator, csrfHeader and csrfToken. In demo mode both token fields are null. In authenticated mode use the returned header and token plus the session cookie and Basic credentials on each unsafe request. Tokens are standard Spring Security session-backed, masked verification values and should not be shared or persisted. The response is no-store.

Owner-only routes: POST /api/orders, POST /api/limit-orders, POST /api/limit-orders/{id}/cancel, POST /api/reset, PUT /api/feed and the Actuator paths. Both identities may GET portfolio data, stream and export, or POST /api/rebalance/preview and /api/risk/stress with a valid CSRF token. Unlisted mutations default to denial. A 401 response challenges for local credentials; a 403 indicates denial or expired/invalid verification. Never automatically replay a mutation after an ambiguous result. Existing request ID idempotency remains distinct from access checks.

Aperture remains one shared simulated account. The optional role split is not tenant isolation or a production authentication architecture.


## Financial event journal (local, V1)

- `GET /api/events?afterId=0&limit=50&type=FILL_EXECUTED` returns ordered
  `items`, `nextAfterId`, and `hasMore`. Omit the type to replay all changes.
  Advance a consumer checkpoint only after processing every returned event;
  an empty page leaves the cursor unchanged. IDs may contain gaps after rollback.
- `GET /api/events/recent?beforeId=123&limit=50` returns newest first and
  `nextBeforeId` (null at the end). Both endpoints allow 1–200 rows and optional
  exact event-type filters. They are read-only, no-store and use existing owner/
  observer local access rules.
- Event types: FILL_EXECUTED, LIMIT_SUBMITTED, LIMIT_CANCELLED, LIMIT_FILLED,
  LIMIT_REJECTED, DEMO_RESET. Prices represent actual cents for fills and limit
  cents for conditional order events. Reset markers have the new seed ledger
  sequence, but no order identifier. The initial bootstrap and historical
  pre-migration fills are not backfilled. Request IDs and ledger sequences can
  recur after reset; use event ID, not order ID, for replay deduplication.
- This is a transactional-outbox foundation, not a message broker, delivery
  acknowledgement or guarantee of tenant isolation. No external messages are sent.


### Local event projection

`GET /api/events/projection` returns lifetime observed totals, checkpoint
(cursor), actual pending row count and latest observed event ID. A pending
count is not computed from an ID difference: rollbacks can leave gaps.
`POST /api/events/projection/advance?limit=100` (1–200) performs one bounded
batch, requires owner + CSRF in authenticated local mode, and returns
processedInBatch, totals and hasMore. It never places orders. Observer users
may read status and `GET /api/events/projection/audit`. The audit independently
aggregates the processed prefix and reports reconciliation without repairing
data. It scans the retained processed history; this is a local learning tool,
not a bounded production audit service.

Lifetime notional counts only FILL_EXECUTED events, using exact integer cents.
LIMIT_FILLED is an order lifecycle event and does not count a second fill.
Reset markers do not clear historical totals; pre-V5 fills and initial seed
positions are excluded. The checkpoint is committed with the read model in
one transaction. No external delivery or Kafka broker is configured.

### Finite event replay and worker inspection

- `GET /api/events?afterId=0&throughId=42&limit=50` optionally bounds the
  ascending replay by an **inclusive** journal high-water ID. Capture a high
  water from `GET /api/events/projection` before a finite replay; reuse that
  value across pages. New events above that boundary are excluded. An inverted
  range returns 400. Omit `throughId` for live replay.
- Projection status additionally reports `oldestPendingEventId` and
  `oldestPendingOccurredAt` (Unix milliseconds); both are null when caught up.
  `pendingCount` counts rows, never the difference between identity values.
- `GET /api/events/projection/inspection` returns `status`, `audit`, and
  `worker`. The status and audit reference one locked checkpoint; worker
  telemetry is a separate in-memory observation, not a transactional verdict.
- `GET /api/events/projection/worker` returns the configured enabled flag,
  interval and batch size, plus the last observation (DISABLED, NOT_RUN, IDLE,
  PROCESSED or ERROR). Before a run, completion and batch fields are null.
  An ERROR has no claimed processed count. No new HTTP mutation is exposed.
  Both identities may read these endpoints in local-auth mode.

### Recover a market execution

`GET /api/orders/execution?requestId=example-001` returns the existing fill in
the current account's paper ledger (same JSON as a successful market order).
It requires a valid 1–80 character request ID of ASCII letters, digits,
underscores or hyphens. Invalid IDs return 400; an absent fill returns 404.
The lookup never creates a trade. In local-auth mode the same owner and
observer read rights apply. A demo reset removes old fills: the durable journal
retains history but request IDs can recur after resets. A missing fill is not
a cancellation or proof that an interrupted client request cannot still arrive;
do not generate a new ID automatically or blindly resubmit.
