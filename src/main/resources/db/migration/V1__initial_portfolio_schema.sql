CREATE TABLE IF NOT EXISTS account (
  id INTEGER PRIMARY KEY CHECK (id = 1),
  cash BIGINT NOT NULL CHECK (cash >= 0),
  realized BIGINT NOT NULL,
  seq BIGINT NOT NULL,
  tick BIGINT NOT NULL,
  running BOOLEAN NOT NULL,
  volatility DOUBLE PRECISION NOT NULL CHECK (volatility > 0)
);
CREATE TABLE IF NOT EXISTS quote (
  symbol VARCHAR(12) PRIMARY KEY,
  price BIGINT NOT NULL CHECK (price > 0),
  reference_price BIGINT NOT NULL CHECK (reference_price > 0)
);
CREATE TABLE IF NOT EXISTS portfolio_position (
  symbol VARCHAR(12) PRIMARY KEY REFERENCES quote(symbol),
  qty BIGINT NOT NULL CHECK (qty > 0),
  cost BIGINT NOT NULL CHECK (cost >= 0)
);
CREATE TABLE IF NOT EXISTS trade_fill (
  request_id VARCHAR(80) PRIMARY KEY,
  seq BIGINT NOT NULL UNIQUE,
  symbol VARCHAR(12) NOT NULL REFERENCES quote(symbol),
  side VARCHAR(4) NOT NULL CHECK (side IN ('buy','sell')),
  qty BIGINT NOT NULL CHECK (qty > 0),
  price BIGINT NOT NULL CHECK (price > 0),
  total BIGINT NOT NULL CHECK (total > 0),
  realized BIGINT NOT NULL,
  executed_at BIGINT NOT NULL
);
CREATE TABLE IF NOT EXISTS equity_snapshot (
  tick BIGINT PRIMARY KEY,
  observed_at BIGINT NOT NULL,
  equity BIGINT NOT NULL CHECK (equity > 0),
  tick_return DOUBLE PRECISION NOT NULL
);
CREATE INDEX IF NOT EXISTS trade_symbol_seq ON trade_fill(symbol,seq);
