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
