package com.aperture.domain;

import java.math.BigInteger;
import java.util.*;

/** Hypothetical mark-to-market shocks, not forecasts. Positive bps increase prices. */
public final class StressScenario {
    private StressScenario() {}
    public record Result(long equityBefore, long equityAfter, long pnl,
                         Map<String,Long> sectorPnl) {}
    public static Result calculate(long cash, Map<String,Long> sectorExposure,
                                   int defaultBps, Map<String,Integer> sectorShocks) {
        validateShock(defaultBps);
        Map<String,Integer> overrides=sectorShocks==null?Map.of():sectorShocks;
        overrides.forEach((sector,bps)->{
            if(!sectorExposure.containsKey(sector)) throw new IllegalArgumentException("Unknown or unheld sector: "+sector);
            if(bps==null) throw new IllegalArgumentException("Null shock");
            validateShock(bps);
        });
        long before=cash, after=cash;
        Map<String,Long> changes=new TreeMap<>();
        for(var entry:sectorExposure.entrySet()){
            long value=entry.getValue();
            if(value<0) throw new IllegalArgumentException("Negative exposure");
            int bps=overrides.getOrDefault(entry.getKey(),defaultBps);
            long stressed=BigInteger.valueOf(value).multiply(BigInteger.valueOf(10_000L+bps))
                        .add(BigInteger.valueOf(5_000)).divide(BigInteger.valueOf(10_000)).longValueExact();
            before=Math.addExact(before,value);after=Math.addExact(after,stressed);
            changes.put(entry.getKey(),Math.subtractExact(stressed,value));
        }
        return new Result(before,after,Math.subtractExact(after,before),Map.copyOf(changes));
    }
    private static void validateShock(int bps){
        if(bps< -10_000||bps>10_000) throw new IllegalArgumentException("Shock must be between -10,000 and 10,000 bps");
    }
}
