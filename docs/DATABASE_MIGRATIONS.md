# Database migrations

Flyway applies versioned SQL from src/main/resources/db/migration. V1 establishes the original schema; V2 adds the side/sequence index for bounded ledger reads. A pristine database runs both migrations. Existing v1.0 installations used schema.sql; baseline-on-migrate marks an existing nonempty schema at version 1 before applying V2. This assumes the existing database matches the original schema; back up the local data directory or PostgreSQL volume and review the schema before upgrading a customized installation.

Never edit an applied migration; add a new numbered SQL file. Flyway checksums detect accidental edits. Do not delete the database merely to make a migration succeed. The PostgreSQL CI service tests migration and concurrent order retries on a fresh isolated database.

The demo reset clears paper trading rows, not Flyway metadata or schema objects.
