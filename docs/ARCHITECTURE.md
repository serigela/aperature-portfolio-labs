# Architecture & data model

## Order execution sequence
```mermaid
sequenceDiagram
    participant B as Browser
    participant C as REST Controller
    participant S as PortfolioService
    participant D as SQL Database
    B->>C: POST /api/orders (id, symbol, qty, side, expectedPrice)
    C->>S: execute(order)
    S->>D: BEGIN + SELECT account FOR UPDATE
    S->>D: Lookup request ID
    alt matching order already filled
        D-->>S: Original fill
        S-->>B: Existing execution
    else new order
        S->>D: Read quote and position
        S->>S: Check quote, cash, inventory and basis
        S->>D: Update cash and position
        S->>D: INSERT trade_fill (unique request ID)
        S->>D: COMMIT
        S-->>B: Confirmed fill
    end
```

Every store mutation is performed through a transaction managed by Spring. Locking an account row prevents concurrent operations from observing inconsistent cash and quantities. The feed also obtains the same lock. The locking granularity intentionally trades throughput for correctness in this single-user lab. If a database update fails, the transaction rolls back. A booking response lost on the network can be recovered with the same request ID.

## Entity relationship diagram

```mermaid
erDiagram
  ACCOUNT {
    int id PK
    bigint cash
    bigint realized
    bigint seq
    bigint tick
    boolean running
    double volatility
  }
  QUOTE {
    string symbol PK
    bigint price
    bigint reference_price
  }
  PORTFOLIO_POSITION {
    string symbol PK,FK
    bigint qty
    bigint cost
  }
  TRADE_FILL {
    string request_id PK
    bigint seq UK
    string symbol FK
    string side
    bigint qty
    bigint price
    bigint total
    bigint realized
    bigint executed_at
  }
  EQUITY_SNAPSHOT {
    bigint tick PK
    bigint observed_at
    bigint equity
    double tick_return
  }
  QUOTE ||--o| PORTFOLIO_POSITION : marks
  QUOTE ||--o{ TRADE_FILL : executes
```

Account is a singleton (ID 1) and all positions, fills and snapshots belong to it logically. Database constraints forbid negative cash, nonpositive quantities and duplicate order IDs.

## Ledger replay

Starting with the initial capital and empty positions, a deterministic replay traverses execution sequences in ascending order. It reapplies the same domain math using the execution price, not today's mark, and compares cash, realized P&L, position quantities and remaining bases. This catches arithmetic drift and accidental balance modifications. Reconciliation here is an on-demand consistency check, not tamper-resistant regulatory audit.

## Quote data and consistency

Synthetic price updates share a common market component and instrument-specific noise. Each price is clamped to at least one cent. After every tick, the service writes equity and the return relative to the previous prices. Trades at current marks preserve equity, ignoring fees. The latest ~300 snapshots are retained. The reference quote is the initial simulation mark (not the prior close).

## Production evolution

A multi-tenant design would use account IDs in all keys and foreign keys, account-scoped locks, identity-derived authorization, versioned migrations, outbox + Kafka for event publication, durable history and separate risk/read projections. A trade processor must be idempotent even after service or broker retries. Do not assume that Kafka delivers an atomic SQL commit and event without an outbox or equivalent protocol.


### Durable financial event boundary

V5 introduces `financial_event`, an append-only application journal independent
of mutable trading tables. Every non-seed successful fill, conditional order
transition, and explicit reset appends under the existing account mutex and
database transaction; a rollback removes the event and the associated trading
mutation. A reset preserves journal IDs. Readers can use ascending replay or
descending audit inspection. The journal grows locally; production retention,
consumer offsets, broker publishing, per-account scoping and external delivery
guarantees are deliberately not implemented.
