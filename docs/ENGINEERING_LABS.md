# Learn the project as an engineering intern

## Lab 1 — Read the code in order

Start with PortfolioMath, then service.execute, then controller.order, then the browser order submit handler. Explain each layer's responsibility in your own words. Locate the exact point at which a database transaction begins and why the account row is locked.

## Lab 2 — Verify the accounting by hand

Pause the market. Write down account equity, cash and two position values. Buy 2 shares of an asset; recompute equity and average basis. Sell one; calculate released basis and realized P&L. Verify the result against the ledger and run reconciliation.

## Lab 3 — Reproduce retries

Run the same curl order twice with the same ID. Compare cash and ledger length. Reuse the ID with a different quantity and confirm HTTP 409. Explain why a new random ID on every network retry is unsafe. Then run the concurrent retry test and identify what prevents duplicate debits.

## Lab 4 — Simulate a failure

Submit a buy that would exceed available cash and a sell exceeding your shares. Both should fail with a useful response. Compare the before/after state and show that the ledger does not change. Review the rollback test.

## Lab 5 — Understand risk

Start the simulated feed, then compare tick volatility in normal and high-volatility modes. Observe drawdown and 95% empirical VaR; do not interpret them as forecasts. Change concentration via a paper trade. Apply a 10% stress shock and manually calculate the expected equity.

## Lab 6 — Query the database

Use a local database SQL client with the appropriate H2 or PostgreSQL connection. Practice queries:

```sql
SELECT symbol, SUM(CASE WHEN side='buy' THEN qty ELSE -qty END) AS net_shares
FROM trade_fill GROUP BY symbol ORDER BY symbol;

SELECT p.symbol,p.qty,p.cost,q.price,p.qty*q.price AS marked_value,
       p.qty*q.price-p.cost AS unrealized
FROM portfolio_position p JOIN quote q ON p.symbol=q.symbol;

SELECT SUM(realized) AS realized_gain FROM trade_fill;
```

The first query should reconcile against position quantities (a fully closed instrument appears as zero net shares, but no portfolio_position row).

## Lab 7 — Design the extension

Propose a Kafka topic design for OrderAccepted, TradeFilled and QuoteUpdated. Specify partition key, event ID, schema evolution, duplicate handling and how the database and event publication stay consistent. Explain the transactional outbox pattern. Sketch an authenticated multi-account data model. Do not claim these planned components already exist.

## Interview preparation

- Why use integer cents?
- What happens if two orders compete for the same cash?
- Why are idempotency keys not the same as database transactions?
- How do you ensure a user cannot purchase at an outdated display price?
- What is the difference between unrealized and realized profit?
- How would you scale risk analytics independent of trade execution?
- How would you verify that replay produces the same materialized positions?
- Why is a 95% VaR value based on synthetic ticks not a real-world risk forecast?

Aim to be able to explain and modify the code yourself before listing this project on your résumé. Be transparent about AI-assisted development.


## Lab — atomic event capture and replay

1. Pause simulated feed; submit a one-share market order, retry the exact same
   request ID, then submit and cancel a conditional order.
2. Open Event journal and compare the accepted event IDs to the trading ledger.
   The successful market retry must not create a second journal row.
3. Request `/api/events?afterId=0&limit=2`, then pass the returned
   `nextAfterId` to the next request. Observe ascending IDs and a bounded page.
4. Reset the demo and reuse an earlier order ID. The reset marker separates the
   new ledger from history; global journal IDs are never intentionally reused.
5. Read EventJournalIntegrationTest's rollback scenario. Explain why an
   asynchronous publish after commit alone can lose an event and why publishing
   before commit can expose an execution that is later rolled back.

Next design exercise: implement a durable per-consumer checkpoint and an
idempotent read model. Explain how a future Kafka publisher can retry without
claiming exactly-once transport. Retention, backpressure, dead-letter policies
and multi-account ownership must be designed before broadening use.


## Lab — durable consumer checkpoint

1. Open Event journal and note the pending row count. Submit a simulated trade
   and refresh; the journal has advanced, but the consumer may lag.
2. Process next 100; check exact-cent totals, checkpoint and audit. Repeat
   the operation when caught up: the second batch processes zero.
3. Examine the rollback and competing-worker tests. An interrupted transaction
   cannot persist a cursor without its materialized totals.
4. Reset the demo. Observe the reset marker and retain lifetime totals.
5. Discuss how to extend this one local consumer to durable, per-account
   offsets, retention, an external broker, poison-event isolation and retries.

## Lab — deterministic event catch-up and ambiguous order results

1. Start the app with the background worker off. Submit three local paper
   orders and record the latest event ID. Replay two events per page with that
   ID as `throughId`; submit another order between pages and verify it is
   excluded from the finite replay.
2. Enable the worker with batch size two and a short interval. Compare
   checkpoint, pending rows, oldest event and outcome after each run.
   Manually advance while the worker is active; explain why the same row lock
   prevents double-counting. Observe the independent audit of the same cursor.
3. Submit a market order with an explicit request ID, discard its response
   and retrieve the existing fill via `GET /api/orders/execution?requestId=...`.
   Compare cash and ledger before and after the GET. Explain why a 404 is not
   proof of cancellation, and why current-ledger IDs are scoped to the reset
   boundary.
4. Review V8 and the worker tests: why does SQL CHECK need explicit
   `IS NOT NULL`, and why do failure outcomes avoid claiming a processed batch?
   Sketch a future broker-delivery state machine with bounded retries and
   idempotent delivery, without claiming the local worker is a Kafka publisher.
