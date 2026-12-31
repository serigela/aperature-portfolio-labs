# Aperture Portfolio Lab

**A database-backed financial engineering simulator** · Java 21 · Spring Boot · SQL · JavaScript

Aperture is a personal learning project for exploring how portfolio management systems calculate balances, process orders, simulate market events, and maintain an auditable ledger. It uses synthetic prices and fictional funds, with no real brokerage connection or client data. It is not affiliated with UBS or any financial institution.

## What you can do

- Open a seeded paper account with $100,000 of starting capital and diversified sample positions.
- Buy and sell whole shares in eight simulated instruments. The server validates cash, inventory, quote freshness and duplicate request IDs.
- See realized/unrealized P&L, average cost basis, marked-to-market equity, sector allocation and position weights.
- Pause or resume the quote feed; change synthetic volatility; run what-if stress analysis.
- Explore historical per-tick volatility, drawdown and empirical 95% historical VaR.
- Export the execution log to CSV and run a server-side ledger reconciliation.
- Inspect health and metrics through Spring Boot Actuator.
- Learn from the in-app engineering guide, architecture documentation, tests, and hands-on engineering labs.

## Quick start (Java 21 + Maven 3.9+)

```bash
git clone https://github.com/serigela/aperature-portfolio-labs.git
cd aperature-portfolio-labs
mvn spring-boot:run
```

Open **http://127.0.0.1:8080**. H2 creates a local file database under `data/`. Refreshing the browser or restarting the application preserves positions and trades. The application binds to loopback by default. Default demo mode requires no credentials or market API keys. Optional local owner/observer access is described below.

To run the PostgreSQL configuration:

```bash
cp .env.example .env
# Replace POSTGRES_PASSWORD with a unique local password in .env
docker compose up --build
```

Open **http://127.0.0.1:8080**. Database files remain in the named Docker volume across restarts. `docker compose down` stops the containers without deleting the database. Do not expose this educational single-user service on a public network.

## Architecture

```mermaid
flowchart LR
    UI["Browser terminal"] -->|HTTP JSON| API["REST controller"]
    API --> SVC["Portfolio service"]
    FEED["Scheduled synthetic feed"] --> SVC
    SVC --> MATH["Pure accounting and risk logic"]
    SVC -->|JDBC / ACID| DB[("H2 or PostgreSQL")]
    DB --> LEDGER["Execution ledger"]
    DB --> STATE["Cash, positions, quotes"]
    DB --> HIST["Equity snapshots"]
    SVC --> AUDIT["Ledger replay / reconciliation"]
    API --> UI
```

The front end is a responsive static JavaScript UI served by Spring Boot. The database is authoritative; the client never authorizes trades or determines their execution price. The backend locks the singleton account row to serialize state changes, uses integer USD cents, and commits cash, positions and the immutable-by-API execution ledger in the same transaction. Duplicate request IDs return the original fill instead of charging twice.

| Component | Responsibility |
|---|---|
| `PortfolioController` | REST endpoints, JSON responses and error mapping |
| `PortfolioService` | Transaction boundaries, SQL persistence, simulation, idempotency and reconciliation |
| `PortfolioMath` | Pure average-cost accounting, equity, volatility, drawdown and historical VaR |
| `MarketFeed` | Scheduled synthetic correlated random walk |
| `db/migration/` | Versioned Flyway constraints, scoped positions, ledger and equity history |
| `app.js` | Dashboard, order ticket, poll loop, controls and error handling |
| `analytics.js` | Read-only presentation calculations |
| `.github/workflows/ci.yml` | Maven and Node test pipeline |

## REST API at a glance

| Method | Path | Description |
|---|---|---|
| GET | `/api/instruments` | Synthetic instrument metadata |
| GET | `/api/portfolio` | Consistent cash, holdings, quotes, fills, returns and snapshots |
| POST | `/api/orders` | Submit idempotent paper order |
| GET | `/api/risk` | Server-computed risk metrics and exposures |
| GET | `/api/audit` | Replay ledger against materialized balances |
| PUT | `/api/feed` | Change simulation running state or volatility |
| POST | `/api/reset` | Explicit destructive **demo** reset |
| GET | `/actuator/health` | Service health |
| GET | `/actuator/metrics` | Runtime metrics names |

Example: submit two shares of a simulated asset (money values are cents).

```bash
curl -X POST http://127.0.0.1:8080/api/orders \
  -H 'Content-Type: application/json' \
  -d '{"id":"demo-buy-001","symbol":"AAPL","side":"buy","qty":2}'
curl http://127.0.0.1:8080/api/audit
```

Retry the same order ID and payload; the same execution is returned. Reusing an ID for a different symbol/side/quantity returns HTTP 409. Include `expectedPrice` in cents to reject a stale quote.

## Database migrations and bounded API reads

Flyway owns schema versioning. See [migration guide](docs/DATABASE_MIGRATIONS.md). The ledger cursor endpoint and read-only sector stress endpoint are documented in the [API contract](docs/API.md). CI includes a PostgreSQL 16 service job in addition to the H2 suite.

## Test and build

```bash
mvn verify
npm test
npm run check
mvn package
java -jar target/portfolio-lab-1.0.0.jar
```

Backend tests cover partial exits, money precision, balance invariants, idempotency, insufficient funds, overselling, stale quotes, concurrent duplicate requests, ledger replay, feed controls and HTTP responses. Frontend tests cover accounting display and risk analytics.

For a deeper walkthrough:
- [Architecture and data model](docs/ARCHITECTURE.md)
- [API contract and failure modes](docs/API.md)
- [Financial math](docs/FINANCIAL_MATH.md)
- [Security and deployment boundaries](docs/SECURITY.md)
- [Hands-on study labs](docs/ENGINEERING_LABS.md)
- [Roadmap and engineering decisions](docs/ROADMAP.md)

## Scope and limitations

This is an educational single-account simulator, not investment advice, a real brokerage, or production-ready banking infrastructure. The quote feed is synthetic and not predictive. No dividends, bid/ask spreads, fees, settlement, tax accounting, short selling, margin, or corporate actions are modeled. The ledger is append-only through normal order APIs, but an intentionally destructive demo reset exists. Equity history is bounded to approximately 300 observations; risk metrics are unannualized and based on the retained sample. Optional local role-based authentication is available. A durable singleton account scope exists, but separate authenticated accounts, immutable external audit storage, real market feeds and production operational hardening remain future work. The UI's existing static demonstration is separate from this full-stack repository.

### Advanced terminal workflow
Use **Transactions** to filter the server-backed execution ledger and load older pages; export the loaded rows to CSV. In **Risk analytics**, enter a default percentage shock, optionally override held sectors, and run a server-calculated simulated scenario. Routine portfolio refreshes use compact API snapshots.

### Monte Carlo risk lab

The Risk analytics page also includes a reproducible bootstrap projection. Select 1–30 simulation ticks, 100–10,000 paths, and a nonnegative seed. After at least 20 observations, the service resamples historical simulated account returns and reports the 5th, median and 95th percentile terminal returns, loss frequency, 95% VaR and expected shortfall. The computation is read-only, bounded, and releases the database transaction before sampling. These projections are educational, not forecasts or current-holdings estimates. See [financial math](docs/FINANCIAL_MATH.md) and [API contract](docs/API.md).

### Cost basis and lot accounting lab

The **Cost basis & lots** workspace replays up to 25,000 executions in sequence, reconstructs first-in-first-out (FIFO) lots, and independently replays the authoritative average-cost policy. It displays per-symbol basis, realized and unrealized P&L, the remaining purchase lots, and aggregate balance checks. Both policies preserve total P&L; only cost attribution differs. Refresh after a trade or quote change. The FIFO view is read-only and does not change the execution policy, ledger, or balances. See the [worked examples](docs/FINANCIAL_MATH.md) and [API contract](docs/API.md).

### Persistent limit orders

The **Limit orders** workspace supports whole-share conditional buys and sells, cancellation, status and filtered history, and a separate reconciliation against recorded fills. Orders survive restarts, match in submission order on active synthetic ticks, and use the same exact-cent accounting path as market execution. Funds are not reserved, and an eligible order can be rejected if cash or inventory has changed. No actual brokerage or real exchange execution is involved.

### Operations console

The **Operations** workspace displays the latest scheduled, bounded reconciliation of the account ledger and conditional-order book. It distinguishes successful, mismatched, disabled, not-yet-run, capacity-limited, failed and stale observations. Checks run every 60 seconds by default (first check after one interval); use the configuration described in [operations runbook](docs/OPERATIONS.md) for local experiments. API responses carry server-generated request correlation IDs and disable caching. The diagnostics are not account isolation or production readiness.

### Local access (optional)

Enable Spring Security role-based access using local-only owner and observer credentials. The owner can perform simulated writes; the observer can inspect the **same** account and run read-only previews. The default loopback demo remains compatible. See the [local access-control lab](docs/LOCAL_ACCESS.md) for setup, CSRF workflow, role checks and limitations. Never deploy publicly.


### Durable event processing and execution recovery

The Event journal workspace shows bounded recorded events, the oldest pending
row, and an independent audit of the same consumer checkpoint. Manual processing
remains available. To experiment with background catch-up locally, set
`PROJECTION_WORKER_ENABLED=true` before starting the app; the default is off.
The optional worker folds a bounded batch into durable lifetime totals, without
placing trades or contacting an external broker. Review the [operations runbook](docs/OPERATIONS.md)
and [engineering labs](docs/ENGINEERING_LABS.md).

If a market-order response is interrupted, use **Check execution** on the
unchanged ticket to query the current-ledger fill by its request ID. A successful
lookup retrieves the original fill without placing another order. Absence does
not cancel an in-flight request; a demo reset also removes old ledger entries.
