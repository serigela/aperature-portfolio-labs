-- A durable scope exists before application seed runs. The account is still
-- intentionally singleton; this migration does not enable multiple tenants.
CREATE TABLE account_scope (id INTEGER PRIMARY KEY CHECK (id=1));
INSERT INTO account_scope(id) VALUES (1);
ALTER TABLE account ADD CONSTRAINT account_scope_fk FOREIGN KEY (id) REFERENCES account_scope(id);
ALTER TABLE portfolio_position ADD COLUMN account_id INTEGER DEFAULT 1 NOT NULL;
ALTER TABLE portfolio_position ADD CONSTRAINT portfolio_position_scope_fk FOREIGN KEY (account_id) REFERENCES account_scope(id);
ALTER TABLE trade_fill ADD COLUMN account_id INTEGER DEFAULT 1 NOT NULL;
ALTER TABLE trade_fill ADD CONSTRAINT trade_fill_scope_fk FOREIGN KEY (account_id) REFERENCES account_scope(id);
ALTER TABLE equity_snapshot ADD COLUMN account_id INTEGER DEFAULT 1 NOT NULL;
ALTER TABLE equity_snapshot ADD CONSTRAINT equity_snapshot_scope_fk FOREIGN KEY (account_id) REFERENCES account_scope(id);
ALTER TABLE benchmark_tick ADD COLUMN account_id INTEGER DEFAULT 1 NOT NULL;
ALTER TABLE benchmark_tick ADD CONSTRAINT benchmark_tick_scope_fk FOREIGN KEY (account_id) REFERENCES account_scope(id);
ALTER TABLE limit_order ADD COLUMN account_id INTEGER DEFAULT 1 NOT NULL;
ALTER TABLE limit_order ADD CONSTRAINT limit_order_scope_fk FOREIGN KEY (account_id) REFERENCES account_scope(id);
ALTER TABLE financial_event ADD COLUMN account_id INTEGER DEFAULT 1 NOT NULL;
ALTER TABLE financial_event ADD CONSTRAINT financial_event_scope_fk FOREIGN KEY (account_id) REFERENCES account_scope(id);
ALTER TABLE event_projection ADD COLUMN account_id INTEGER DEFAULT 1 NOT NULL;
ALTER TABLE event_projection ADD CONSTRAINT event_projection_scope_fk FOREIGN KEY (account_id) REFERENCES account_scope(id);
CREATE INDEX fill_account_seq ON trade_fill(account_id,seq);
CREATE INDEX event_account_cursor ON financial_event(account_id,event_id);
CREATE INDEX order_account_status_seq ON limit_order(account_id,status,order_seq);
