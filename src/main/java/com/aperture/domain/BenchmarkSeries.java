package com.aperture.domain;

import java.util.*;

/** Matched-period index series, normalized to 100 at the start of the observed window. */
public final class BenchmarkSeries {
    private BenchmarkSeries(){}
    public record Point(long tick,double portfolioIndex,double benchmarkIndex){}
    public static List<Point> normalize(List<BenchmarkAnalytics.Pair> pairs){
        BenchmarkAnalytics.validate(pairs);
        if(pairs.isEmpty())return List.of();
        var points=new ArrayList<Point>();double portfolio=100,benchmark=100;
        points.add(new Point(pairs.getFirst().tick()-1,portfolio,benchmark));
        for(var pair:pairs){
            portfolio*=1+pair.portfolioReturn();benchmark*=1+pair.benchmarkReturn();
            points.add(new Point(pair.tick(),portfolio,benchmark));
        }
        return List.copyOf(points);
    }
}
