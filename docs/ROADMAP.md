# Engineering decisions and roadmap

## Decisions
- **ADR 001 — Monolith first:** Spring Boot + JDBC + relational storage keeps consistency boundaries clear. Avoid distributed components until a meaningful requirement emerges.
- **ADR 002 — Integer cents:** exact arithmetic protects ledger invariants. Use decimal arithmetic only when required for ratios or financial instruments with finer precision.
- **ADR 003 — Account row lock:** a simple relational lock makes execution, feed ticks and snapshot assembly consistent. The app favors correctness over throughput.
- **ADR 004 — Separate pure domain logic:** accounting methods have no database dependency, allowing deterministic tests.
- **ADR 005 — Polling:** a lightweight frontend polls snapshots. WebSockets/SSE are potential improvements for high-frequency streaming, not simulated here.
- **ADR 006 — Local by default:** H2 is convenient for study; PostgreSQL Compose offers a realistic local alternative. Neither configuration exposes the database publicly.

## Backlog
| Priority | Feature | Acceptance criteria |
|---|---|---|
| P0 | PostgreSQL integration test profile | CI runs the same order and retry scenarios with an isolated test database |
| P0 | Flyway migrations | Versioned schema upgrades; existing data preserved |
| P1 | Authentication and tenancy | Account derived from authenticated identity, isolation tests and authorization |
| P1 | Reconciliation scheduling | Periodic checks, alert on discrepancies; no mutation during replay |
| P1 | Quotes via SSE | Clients reconnect without missed sequence awareness |
| P1 | Ledger pagination | Stable cursor, filters, efficient indexes, capped responses |
| P2 | Kafka transactional outbox | DB commit creates event; consumer deduplicates |
| P2 | Observability | Structured request IDs, traces, latency and rejection metrics |
| P2 | Portfolio risk service | Separate asynchronous read model, defined model assumptions and confidence intervals |
| P2 | Browser E2E tests | Cover trade, rejection, CSV, refresh persistence and mobile viewport |

These are planned improvements, not completed functionality.
