package com.aperture.domain;

import java.math.BigInteger;
import java.util.*;

/** Read-only, long-only whole-share planning at one immutable set of simulated quotes. */
public final class RebalancePlanner {
    private RebalancePlanner() {}
    public record Row(String symbol,long price,long currentShares,long targetShares,long deltaShares,
                      int targetBps,long currentValue,long projectedValue,double currentBps,double projectedBps) {}
    public record Plan(long tick,long seq,long equity,long currentCash,long projectedCash,int cashTargetBps,
                       long buyNotional,long sellNotional,double turnover,double driftBeforeBps,double driftAfterBps,List<Row> rows) {}

    public static Plan plan(long tick,long seq,long cash,Map<String,PortfolioMath.Position> positions,Map<String,Long> quotes,AllocationTargets targets) {
        if (cash < 0 || positions == null || quotes == null || targets == null) throw new IllegalArgumentException("Invalid portfolio snapshot");
        long equity=cash;
        var symbols=Instrument.UNIVERSE.stream().map(Instrument::symbol).toList();
        if (!symbols.containsAll(positions.keySet())) throw new IllegalArgumentException("Unknown position");
        for (String symbol : symbols) {
            Long price=quotes.get(symbol);
            if (price==null || price<=0) throw new IllegalArgumentException("Missing or invalid mark: "+symbol);
            equity=Math.addExact(equity,Math.multiplyExact(positions.getOrDefault(symbol,new PortfolioMath.Position(0,0)).qty(),price));
        }
        if (equity<=0) throw new IllegalArgumentException("Positive equity required");
        long buys=0,sells=0,projectedInvested=0;
        double before=0,after=0;
        var rows=new ArrayList<Row>();
        for (String symbol : symbols) {
            long price=quotes.get(symbol), current=positions.getOrDefault(symbol,new PortfolioMath.Position(0,0)).qty();
            int bps=targets.bps(symbol);
            long desired=BigInteger.valueOf(equity).multiply(BigInteger.valueOf(bps))
                .divide(BigInteger.valueOf(AllocationTargets.TOTAL_BPS).multiply(BigInteger.valueOf(price))).longValueExact();
            long currentValue=Math.multiplyExact(current,price), projected=Math.multiplyExact(desired,price), delta=desired-current;
            projectedInvested=Math.addExact(projectedInvested,projected);
            if(delta>0)buys=Math.addExact(buys,Math.multiplyExact(delta,price));
            else if(delta<0)sells=Math.addExact(sells,Math.multiplyExact(-delta,price));
            double cb=weight(currentValue,equity),pb=weight(projected,equity);
            before+=Math.abs(cb-bps);after+=Math.abs(pb-bps);
            rows.add(new Row(symbol,price,current,desired,delta,bps,currentValue,projected,cb,pb));
        }
        long projectedCash=equity-projectedInvested;
        before+=Math.abs(weight(cash,equity)-targets.cashBps());
        after+=Math.abs(weight(projectedCash,equity)-targets.cashBps());
        return new Plan(tick,seq,equity,cash,projectedCash,targets.cashBps(),buys,sells,
            ((double)buys+sells)/equity,before/2,after/2,List.copyOf(rows));
    }
    private static double weight(long amount,long equity){return (double)amount/equity*AllocationTargets.TOTAL_BPS;}
}
