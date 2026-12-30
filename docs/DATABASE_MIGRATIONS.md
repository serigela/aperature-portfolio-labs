# Database migrations

Flyway applies versioned SQL from src/main/resources/db/migration. V1 establishes the original schema; V2 adds the side/sequence index for bounded ledger reads. V3 introduces a separate synthetic benchmark tick table. V4 introduces the persistent conditional order table, status constraints and FIFO index. A pristine database runs all four migrations. Existing v1.0 installations used schema.sql; baseline-on-migrate marks an existing nonempty schema at version 1 before applying subsequent migrations. This assumes the existing database matches the original schema; back up the local data directory or PostgreSQL volume and review the schema before upgrading a customized installation.

Never edit an applied migration; add a new numbered SQL file. Flyway checksums detect accidental edits. Do not delete the database merely to make a migration succeed. The PostgreSQL CI service tests migration and concurrent order retries on a fresh isolated database.

The demo reset clears paper trading rows, not Flyway metadata or schema objects.

V4 adds no rows and modifies no existing ledger or account data. Conditional order state and fills commit in the same database transaction; reset clears the conditional order table before the account and ledger. Back up any customized database before upgrading; migration rollback requires a compatible restore, not editing an applied script.

### V7 — local account ownership

A seeded singleton `account_scope` precedes the application account bootstrap.
Existing portfolio, fill, equity history, benchmark, limit order, journal and
projection rows receive account_id 1 with a foreign key. No journal or cursor
is dropped, and the reset continues to retain the durable history. Indexes
cover scoped ledger, journal and order access. The migration is additive;
the previous globally unique business keys remain unchanged.
