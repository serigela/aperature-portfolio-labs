-- Enforce the version-one envelope's sequencing rules independently of Java.
-- Explicit IS NOT NULL predicates are necessary because SQL CHECK accepts UNKNOWN.
ALTER TABLE financial_event ADD CONSTRAINT event_lifecycle_shape CHECK (
    (event_type='DEMO_RESET' AND ledger_seq IS NOT NULL AND reason IS NULL)
 OR (event_type='FILL_EXECUTED' AND ledger_seq IS NOT NULL AND ledger_seq>0
     AND order_seq IS NULL AND reason IS NULL)
 OR (event_type='LIMIT_FILLED' AND ledger_seq IS NOT NULL AND ledger_seq>0
     AND order_seq IS NOT NULL)
 OR (event_type IN ('LIMIT_SUBMITTED','LIMIT_CANCELLED','LIMIT_REJECTED')
     AND ledger_seq IS NULL AND order_seq IS NOT NULL)
);
ALTER TABLE financial_event ADD CONSTRAINT event_quantity_bound
    CHECK (quantity IS NULL OR quantity BETWEEN 1 AND 100000);
