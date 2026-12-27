package com.aperture.domain;

import java.util.*;

/** Explicit target weights in integer basis points; omitted instruments target zero. */
public record AllocationTargets(Map<String,Integer> weights) {
    public static final int TOTAL_BPS = 10_000;
    private static final Set<String> SYMBOLS = Set.copyOf(Instrument.UNIVERSE.stream().map(Instrument::symbol).toList());
    public AllocationTargets {
        if (weights == null || weights.size() > SYMBOLS.size()) throw new IllegalArgumentException("Invalid allocation targets");
        int total = 0;
        for (var entry : weights.entrySet()) {
            if (!SYMBOLS.contains(entry.getKey()) || entry.getValue() == null || entry.getValue() < 0 || entry.getValue() > TOTAL_BPS)
                throw new IllegalArgumentException("Unknown symbol or invalid target basis points");
            total += entry.getValue();
        }
        if (total > TOTAL_BPS) throw new IllegalArgumentException("Asset targets must not exceed 100%");
        weights = Map.copyOf(weights);
    }
    public int cashBps() { return TOTAL_BPS - weights.values().stream().mapToInt(Integer::intValue).sum(); }
    public int bps(String symbol) { return weights.getOrDefault(symbol,0); }
}
