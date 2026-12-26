package com.aperture.domain;

import java.util.List;

/** Complete fixed-length observation windows; incomplete windows never masquerade as full periods. */
public final class RollingPerformance {
    private RollingPerformance() {}
    public record Window(int ticks, int available, Double cumulativeReturn, Double volatility) {}
    public static List<Window> windows(List<Double> returns){
        ReturnAnalytics.validate(returns);
        return List.of(10,30,100,300).stream().map(n->{
            int available=Math.min(n,returns.size());
            if(available<n)return new Window(n,available,null,null);
            var s=ReturnAnalytics.summarize(returns.subList(returns.size()-n,returns.size()));
            return new Window(n,n,s.cumulativeReturn(),s.volatility());
        }).toList();
    }
}
