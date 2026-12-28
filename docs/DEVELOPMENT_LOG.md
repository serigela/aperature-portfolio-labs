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
