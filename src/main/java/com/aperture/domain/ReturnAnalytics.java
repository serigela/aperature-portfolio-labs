package com.aperture.domain;

import java.util.List;

/** Unannualized tick-based return statistics; no market calendar or risk-free proxy. */
public final class ReturnAnalytics {
    private ReturnAnalytics() {}
    public record Summary(int observations, double cumulativeReturn, double meanReturn, double volatility,
                          double downsideDeviation, Double sharpe, Double sortino, double positiveFrequency,
                          Double historicalExpectedShortfall95) {}

    public static Summary summarize(List<Double> returns) {
        validate(returns);
        int n=returns.size();
        if(n==0)return new Summary(0,0,0,0,0,null,null,0,null);
        double compound=1, downsideSquares=0;
        int positive=0;
        for(double r:returns){
            compound*=1+r;
            downsideSquares+=Math.min(0,r)*Math.min(0,r);
            if(r>0)positive++;
        }
        double mean=returns.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
        double volatility=PortfolioMath.sampleVolatility(returns), downside=Math.sqrt(downsideSquares/n);
        Double es=null;
        if(n>=20){
            var sorted=returns.stream().sorted().toList();
            int tail=(n+19)/20;
            es=Math.max(0,-sorted.subList(0,tail).stream().mapToDouble(Double::doubleValue).average().orElseThrow());
        }
        return new Summary(n,compound-1,mean,volatility,downside,volatility>0?mean/volatility:null,
            downside>0?mean/downside:null,positive/(double)n,es);
    }
    static void validate(List<Double> returns){
        if(returns==null || returns.size()>300)throw new IllegalArgumentException("Expected at most 300 tick returns");
        for(Double r:returns)if(r==null||!Double.isFinite(r)||r< -1||r>1)
            throw new IllegalArgumentException("Invalid synthetic tick return");
    }
}
