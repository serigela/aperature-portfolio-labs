-- Single named local consumer, independent of the mutable trading account.
CREATE TABLE event_projection (
    id INTEGER PRIMARY KEY CHECK (id=1),
    cursor_id BIGINT NOT NULL DEFAULT 0 CHECK (cursor_id>=0),
    processed BIGINT NOT NULL DEFAULT 0 CHECK (processed>=0),
    buy_fills BIGINT NOT NULL DEFAULT 0 CHECK (buy_fills>=0),
    sell_fills BIGINT NOT NULL DEFAULT 0 CHECK (sell_fills>=0),
    buy_notional BIGINT NOT NULL DEFAULT 0 CHECK (buy_notional>=0),
    sell_notional BIGINT NOT NULL DEFAULT 0 CHECK (sell_notional>=0),
    submitted BIGINT NOT NULL DEFAULT 0 CHECK (submitted>=0),
    cancelled BIGINT NOT NULL DEFAULT 0 CHECK (cancelled>=0),
    matched BIGINT NOT NULL DEFAULT 0 CHECK (matched>=0),
    rejected BIGINT NOT NULL DEFAULT 0 CHECK (rejected>=0),
    resets BIGINT NOT NULL DEFAULT 0 CHECK (resets>=0),
    last_reset BIGINT NOT NULL DEFAULT 0 CHECK (last_reset>=0 AND last_reset<=cursor_id)
);
INSERT INTO event_projection(id) VALUES (1);
