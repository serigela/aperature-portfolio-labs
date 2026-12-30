# Engineering decisions and roadmap

## Decisions
- **ADR 001 — Monolith first:** Spring Boot + JDBC + relational storage keeps consistency boundaries clear. Avoid distributed components until a meaningful requirement emerges.
- **ADR 002 — Integer cents:** exact arithmetic protects ledger invariants. Use decimal arithmetic only when required for ratios or financial instruments with finer precision.
- **ADR 003 — Account row lock:** a simple relational lock makes execution, feed ticks and snapshot assembly consistent. The app favors correctness over throughput.
- **ADR 004 — Separate pure domain logic:** accounting methods have no database dependency, allowing deterministic tests.
- **ADR 005 — Snapshot transport:** bounded SSE with REST fallback; clients may miss intermediate synthetic snapshots. Do not confuse the stream with a durable execution log.
- **ADR 006 — Local by default:** H2 is convenient for study; PostgreSQL Compose offers a realistic local alternative. Neither configuration exposes the database publicly.

## Backlog
| Priority | Feature | Acceptance criteria |
|---|---|---|
| P0 | PostgreSQL integration test profile | Implemented PostgreSQL service CI and concurrency/migration tests; verify CI |
| P0 | Flyway migrations | Implemented V1 baseline and V2 index; review upgrades of customized databases |
| P1 | Authentication and tenancy | Optional local owner/observer RBAC and CSRF implemented; account ownership migration and isolation tests remain |
| P1 | Reconciliation scheduling | Implemented local bounded dual-audit cache, explicit outcomes and timer; external alerts and checkpoints remain |
| P1 | Quotes via SSE | Implemented latest-state SSE and REST fallback; durable delivery and gap recovery remain |
| P1 | Ledger pagination | API and dashboard implemented; compact snapshot polling, filtered cursors and loaded-row CSV |
| P2 | Kafka transactional outbox | Local transactional event capture and cursor replay implemented; durable local checkpoint and reconciled idempotent projection implemented; external broker delivery, retry policies, retention and account scoping remain |
| P2 | Observability | Server-generated request IDs and reconciliation timer implemented; distributed traces, rejection metrics and alerting remain |
| P2 | Portfolio risk service | Separate asynchronous read model, defined model assumptions and confidence intervals |
| P2 | Browser E2E tests | Cover trade, rejection, CSV, refresh persistence and mobile viewport |

Status is recorded in the acceptance criteria. Unfinished work remains backlog, not a claim of production readiness.
