package com.aperture.domain;

import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/** Bootstrap observed synthetic tick returns. This is an educational, non-predictive model. */
public final class BootstrapRisk {
    public static final int MIN_OBSERVATIONS = 20;
    public static final int MAX_OBSERVATIONS = 300;
    private BootstrapRisk() {}

    public record Settings(int horizonTicks, int paths, int seed) {
        public Settings {
            if (horizonTicks < 1 || horizonTicks > 30)
                throw new IllegalArgumentException("Horizon must be 1–30 ticks");
            if (paths < 100 || paths > 10_000)
                throw new IllegalArgumentException("Paths must be 100–10000");
            if (seed < 0) throw new IllegalArgumentException("Seed must be nonnegative");
        }
    }
    public record Result(int horizonTicks, int paths, int seed, int observations,
                         double p05, double median, double p95, double probabilityLoss,
                         double var95, double expectedShortfall95) {}

    public static Result simulate(List<Double> observed, Settings settings) {
        if (observed.size() < MIN_OBSERVATIONS || observed.size() > MAX_OBSERVATIONS)
            throw new IllegalArgumentException("Bootstrap requires 20–300 observed tick returns");
        double[] returns = new double[observed.size()];
        for (int i = 0; i < returns.length; i++) {
            Double r = observed.get(i);
            if (r == null || !Double.isFinite(r) || r < -1 || r > 1)
                throw new IllegalArgumentException("Invalid observed return");
            returns[i] = r;
        }
        SplittableRandom random = new SplittableRandom(settings.seed());
        double[] outcomes = new double[settings.paths()];
        int losses = 0;
        for (int i = 0; i < outcomes.length; i++) {
            double multiplier = 1;
            for (int tick = 0; tick < settings.horizonTicks(); tick++)
                multiplier *= 1 + returns[random.nextInt(returns.length)];
            outcomes[i] = multiplier - 1;
            if (outcomes[i] < 0) losses++;
        }
        Arrays.sort(outcomes);
        int tailCount = (outcomes.length + 19) / 20;
        double tailMean = 0;
        for (int i = 0; i < tailCount; i++) tailMean += outcomes[i] / tailCount;
        double p05 = outcomes[tailCount - 1];
        return new Result(settings.horizonTicks(), settings.paths(), settings.seed(), returns.length,
                p05, nearestRank(outcomes, 50), nearestRank(outcomes, 95),
                losses / (double) outcomes.length, Math.max(0, -p05), Math.max(0, -tailMean));
    }

    private static double nearestRank(double[] sorted, int percentile) {
        return sorted[(percentile * sorted.length + 99) / 100 - 1];
    }
}
