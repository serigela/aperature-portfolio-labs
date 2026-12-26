-- Persistent conditional orders are independent of executed fills.
CREATE TABLE limit_order (
    request_id VARCHAR(80) PRIMARY KEY,
    order_seq BIGINT NOT NULL UNIQUE CHECK (order_seq > 0),
    symbol VARCHAR(16) NOT NULL,
    side VARCHAR(4) NOT NULL CHECK (side IN ('buy','sell')),
    quantity BIGINT NOT NULL CHECK (quantity BETWEEN 1 AND 100000),
    limit_price BIGINT NOT NULL CHECK (limit_price > 0),
    status VARCHAR(12) NOT NULL CHECK (status IN ('OPEN','FILLED','CANCELLED','REJECTED')),
    created_tick BIGINT NOT NULL,
    created_at BIGINT NOT NULL,
    updated_at BIGINT NOT NULL,
    fill_seq BIGINT,
    reason VARCHAR(200),
    CHECK ((status='FILLED' AND fill_seq IS NOT NULL) OR (status<>'FILLED' AND fill_seq IS NULL))
);
CREATE INDEX idx_limit_order_status_seq ON limit_order(status,order_seq);
