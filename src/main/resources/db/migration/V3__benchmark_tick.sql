-- Existing account snapshots remain unchanged; paired returns start at the next simulated tick.
CREATE TABLE benchmark_tick (
    tick BIGINT PRIMARY KEY CHECK (tick > 0),
    benchmark_return DOUBLE PRECISION NOT NULL
);
