# Development log

## 2026-12-24 — Financial control and persistence sprint

Implemented in the feature branch:
- Strict numeric JSON validation, stable malformed-input errors.
- Flyway schema baseline and index migration.
- Descending ledger cursors and optional filters.
- Ledger sequence-gap and invalid-replay detection.
- Sector-specific stress scenarios with exact cents and bounded shocks.
- PostgreSQL service integration checks in CI.
- API, database migration, and financial math documentation.

Verification: see the associated branch workflow; this log describes implemented code, not a claim that tests passed before CI completes.

Next: wire bounded ledger reads and stress scenarios into the dashboard; add account isolation and authorization; design a limit-order lifecycle with reservations and cancellation. Keep real funds, real market feeds and client data out of scope.

### Second sprint — terminal integration
- Compact snapshot opt-out avoids full ledger reads on routine polling and server risk calculations.
- Cursor-backed ledger filters, loaded-row exports and refresh controls.
- Server-calculated sector stress scenarios with per-sector overrides and exact basis points.
- Added frontend pure helper tests and API contract checks. See branch CI for verified outcomes.

## 2026-12-27 — Operations and reconciliation controls

- Extracted deterministic replay and added a consistent bounded check across ledger and limit-order lifecycle.
- Added scheduled cached observations, Micrometer outcome timing, local Operations workspace and post-commit reset invalidation.
- Added request correlation, non-cacheable API headers, cross-origin browser mutation guard and bounded terminal JSON requests without automatic execution retry.
- Added domain, service, HTTP and frontend tests; expanded JavaScript syntax checks and packaged smoke coverage.
- Local verification: Node tests and syntax checks passed; packaged Java build and PostgreSQL integration require CI because this workspace has no Maven or JDK compiler. See the branch workflow for actual backend outcomes.

Next: inspect CI, then prioritize authenticated account isolation, independent checkpointed ledger replay, and external alerting. No public deployment or real trading functionality.

## 2026-12-27 — Local access-control sprint

- Added opt-in BCrypt owner/observer authentication with explicit write authorization and session-bound CSRF. Demo mode remains backward compatible. Both roles share the fictional account; no claim of tenant isolation.
- Added session capabilities endpoint, stable redacted authorization errors, low-cardinality authentication metrics and loopback Host validation.
- Added session-aware terminal transport, role-specific controls, fail-closed recheck and local Compose configuration.
- Added settings, role/CSRF/session, role-specific read surface and packaged authentication checks, plus a local security study lab.
- Local verification: Node tests and module syntax checks plus shell syntax and diff checks; Maven/JDK compiler unavailable in workspace, so Java and packaged verification rely on branch CI.

Next: implement authenticated account ownership across schema, orders, positions, snapshots, risk and reset transactions.


## 2026-12-29 — Transactional event journal milestone

- Added non-destructive V5 schema, exact-cent typed envelopes and mandatory
  transaction participation for financial event writes.
- Captured market fills, conditional submission/cancellation/matching and demo
  reset boundaries; retries do not create extra event rows.
- Implemented ascending event replay and newest-first inspection with bounded
  keyset pagination, local role protection, no-store HTTP responses and terminal
  inspection with type filters.
- Added H2, PostgreSQL, HTTP authorization, frontend and packaged smoke tests;
  added an API contract and event-driven engineering lab.
- Verification: all 40 Node tests and 32 JavaScript syntax checks passed locally;
  shell syntax checks passed. Maven and javac are unavailable here, so Java, H2,
  PostgreSQL and packaged checks require branch CI.
  See actual workflow results, not this log, for their outcomes.

Next: durable consumer checkpoint and idempotent projection; then account-scoped
schema and authorization. The event journal is single-account, local only, and
does not represent broker delivery or real trades.


## 2026-12-29 — Durable consumer projection

- Added V6 checkpoint migration; fold committed events into lifetime exact-cent
  totals with a row-locked bounded consumer transaction.
- Added pending row/high-water visibility, independent SQL reconciliation,
  role-protected manual advance, terminal checkpoint controls and tests for
  retries, competing workers, rollback, reset and PostgreSQL.
- Added study lab and API contract. No Kafka, real money, external delivery or
  multi-account claims. Full Java/PostgreSQL verification runs in CI; this
  workspace lacks Maven and javac. Node and shell checks run locally.

Next: account-scoped ownership and isolation, durable broker-delivery
checkpoints, retention and bounded reconciliation policies.

## 2026-12-31 — Bounded event processing and execution recovery

- Enforced persisted journal envelope validation and additive V8 lifecycle and
  quantity constraints; covered an existing checkpoint's migration.
- Added finite high-water replay, oldest-pending-event diagnostics, and a
  consistent projection status/audit inspection.
- Implemented an opt-in fixed-delay local projection worker with bounded
  batches, explicit outcomes, and runtime metrics. Manual and scheduled
  advancement share the same durable checkpoint lock.
- Added read-only current-ledger execution lookup and terminal recovery for
  ambiguous market-order responses; verified returned execution identity,
  guarded in-flight ticket edits, invalidated stale derived views at reset
  and access boundaries, and exposed conditional event lifecycle details.
- Extended H2, PostgreSQL, local authorization, JS and packaged smoke tests,
  and refreshed the API, migration, operations and study-lab documentation.

Verification in the development workspace: 48 Node tests and 36 JS syntax
checks passed; shell syntax and Git whitespace checks passed. This environment
has a Java 21 runtime but no Maven or Java compiler, so Java compilation, H2,
PostgreSQL and packaged application verification require the branch CI results.
The branch remains isolated from main until those results are checked.

Next: improve bounded reconciliation and durable recovery, separate genuinely
isolated accounts and permissions, then design broker delivery with retry,
retention and poison-event policy. This remains a synthetic local educational
simulator, not a connection to a financial institution or actual funds.
