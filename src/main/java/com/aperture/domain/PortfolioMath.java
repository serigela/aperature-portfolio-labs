package com.aperture.domain;

import java.math.BigInteger;
import java.util.List;
import java.util.Objects;

/** Pure accounting rules. Money is integer USD cents; no floating point for ledger balances. */
public final class PortfolioMath {
    private PortfolioMath() {}
    public static final long STARTING_CASH = 10_000_000L;
    public enum Side { buy, sell }
    public record Position(long qty, long cost) {
        public Position {
            if (qty < 0 || cost < 0 || (qty == 0 && cost != 0)) throw new IllegalArgumentException("Invalid position");
        }
    }
    public record Fill(long cash, Position position, long realized, long total) {}
    public static Fill execute(long cash, Position position, Side side, long quantity, long price) {
        Objects.requireNonNull(position);
        Objects.requireNonNull(side);
        if (!OrderConstraints.validQuantity(quantity) || price < 1) throw new IllegalArgumentException("Invalid quantity or price");
        long total = Math.multiplyExact(quantity, price);
        if (side == Side.buy) {
            if (cash < total) throw new IllegalArgumentException("Insufficient simulated cash");
            return new Fill(cash - total, new Position(Math.addExact(position.qty, quantity),
                    Math.addExact(position.cost, total)), 0, total);
        }
        if (quantity > position.qty) throw new IllegalArgumentException("Not enough shares to sell");
        // Exact proportional basis; ties round half-up to cents. Full exit consumes all residual basis.
        long basis = quantity == position.qty ? position.cost :
                BigInteger.valueOf(position.cost).multiply(BigInteger.valueOf(quantity)).multiply(BigInteger.TWO)
                .add(BigInteger.valueOf(position.qty)).divide(BigInteger.valueOf(position.qty).multiply(BigInteger.TWO)).longValueExact();
        return new Fill(Math.addExact(cash, total), new Position(position.qty - quantity, position.cost - basis),
                Math.subtractExact(total, basis), total);
    }
    public static long equity(long cash, List<Long> values) {
        return values.stream().reduce(cash, Math::addExact);
    }
    public static double sampleVolatility(List<Double> returns) {
        if (returns.size() < 2) return 0;
        double mean = returns.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        return Math.sqrt(returns.stream().mapToDouble(r -> Math.pow(r - mean, 2)).sum() / (returns.size() - 1));
    }
    public static double maxDrawdown(List<Long> equity) {
        double peak = 0, result = 0;
        for (long v : equity) {
            peak = Math.max(peak, v);
            if (peak > 0) result = Math.max(result, (peak - v) / peak);
        }
        return result;
    }
    /** Empirical lower-tail loss fraction. Not annualized or a real market risk estimate. */
    public static double historicalVar(List<Double> returns, double confidence) {
        if (returns.isEmpty()) return 0;
        if (confidence <= 0 || confidence >= 1) throw new IllegalArgumentException("Confidence must be between 0 and 1");
        var sorted = returns.stream().sorted().toList();
        int index = Math.max(0, (int)Math.ceil((1-confidence) * sorted.size()) - 1);
        return Math.max(0, -sorted.get(index));
    }
}
