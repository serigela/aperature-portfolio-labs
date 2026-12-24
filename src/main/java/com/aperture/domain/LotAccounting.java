package com.aperture.domain;

import java.util.*;
import com.aperture.domain.PortfolioMath.Position;
import com.aperture.domain.PortfolioMath.Side;

/** Independent FIFO and authoritative average-cost replay; integer USD cents throughout. */
public final class LotAccounting {
    public static final int MAX_FILLS = 25_000;
    public static final int LOT_PREVIEW_LIMIT = 100;
    private LotAccounting() {}

    public record Execution(long seq, String symbol, Side side, long quantity, long price) {}
    public record Lot(long buySeq, long quantity, long price) {
        long cost() { return Math.multiplyExact(quantity, price); }
    }
    public record Totals(long basis, long realized, long unrealized, long totalPnl) {
        static Totals of(long basis, long realized, long market) {
            long unrealized = Math.subtractExact(market, basis);
            return new Totals(basis, realized, unrealized, Math.addExact(realized, unrealized));
        }
    }
    public record Row(String symbol, long quantity, long marketValue, Totals averageCost,
                      Totals fifo, int openLotCount, List<Lot> openLots) {}
    public record Result(long cash, long equity, long fillCount, Totals averageCost, Totals fifo, List<Row> rows) {}

    private static final class Holding {
        Position average = new Position(0, 0);
        long averageRealized, fifoRealized;
        final Deque<Lot> lots = new ArrayDeque<>();

        void apply(Execution execution, PortfolioMath.Fill averageFill) {
            average = averageFill.position();
            averageRealized = Math.addExact(averageRealized, averageFill.realized());
            if (execution.side() == Side.buy) {
                lots.addLast(new Lot(execution.seq(), execution.quantity(), execution.price()));
                return;
            }
            long outstanding = execution.quantity(), released = 0;
            while (outstanding > 0) {
                Lot lot = lots.removeFirst();
                long consumed = Math.min(outstanding, lot.quantity());
                released = Math.addExact(released, Math.multiplyExact(consumed, lot.price()));
                outstanding -= consumed;
                if (consumed < lot.quantity())
                    lots.addFirst(new Lot(lot.buySeq(), lot.quantity() - consumed, lot.price()));
            }
            fifoRealized = Math.addExact(fifoRealized, Math.subtractExact(averageFill.total(), released));
        }

        Row mark(String symbol, Map<String, Long> quotes) {
            long quantity = average.qty();
            long market = 0;
            if (quantity > 0) {
                Long price = quotes.get(symbol);
                if (price == null || price < 1) throw new IllegalArgumentException("Missing positive mark for " + symbol);
                market = Math.multiplyExact(quantity, price);
            }
            long fifoBasis = 0, fifoQty = 0;
            for (Lot lot : lots) {
                fifoBasis = Math.addExact(fifoBasis, lot.cost());
                fifoQty = Math.addExact(fifoQty, lot.quantity());
            }
            if (fifoQty != quantity) throw new IllegalStateException("FIFO quantity differs from average-cost replay");
            return new Row(symbol, quantity, market, Totals.of(average.cost(), averageRealized, market),
                    Totals.of(fifoBasis, fifoRealized, market), lots.size(),
                    lots.stream().limit(LOT_PREVIEW_LIMIT).toList());
        }
    }

    public static Result compare(List<Execution> executions, Map<String, Long> quotes) {
        if (executions.size() > MAX_FILLS) throw new IllegalArgumentException("Accounting comparison supports up to 25000 fills");
        Map<String, Holding> holdings = new TreeMap<>();
        long cash = PortfolioMath.STARTING_CASH, next = 1;
        for (Execution e : executions) {
            if (e.seq() != next++ || e.symbol() == null || e.symbol().isBlank() || e.side() == null)
                throw new IllegalArgumentException("Invalid execution sequence or identity");
            Holding h = holdings.computeIfAbsent(e.symbol(), key -> new Holding());
            var fill = PortfolioMath.execute(cash, h.average, e.side(), e.quantity(), e.price());
            cash = fill.cash();
            h.apply(e, fill);
        }
        List<Row> rows = holdings.entrySet().stream().map(e -> e.getValue().mark(e.getKey(), quotes)).toList();
        long market = 0, avgBasis = 0, fifoBasis = 0, avgRealized = 0, fifoRealized = 0;
        for (Row row : rows) {
            market = Math.addExact(market, row.marketValue());
            avgBasis = Math.addExact(avgBasis, row.averageCost().basis());
            fifoBasis = Math.addExact(fifoBasis, row.fifo().basis());
            avgRealized = Math.addExact(avgRealized, row.averageCost().realized());
            fifoRealized = Math.addExact(fifoRealized, row.fifo().realized());
        }
        long equity = Math.addExact(cash, market);
        Totals average = Totals.of(avgBasis, avgRealized, market), fifo = Totals.of(fifoBasis, fifoRealized, market);
        long lifetime = Math.subtractExact(equity, PortfolioMath.STARTING_CASH);
        if (average.totalPnl() != lifetime || fifo.totalPnl() != lifetime)
            throw new IllegalStateException("Accounting identity failed");
        return new Result(cash, equity, executions.size(), average, fifo, rows);
    }
}
