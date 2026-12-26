package com.aperture.domain;

import java.util.*;

/** Paired per-tick synthetic account and benchmark analytics. No annualization or real market data. */
public final class BenchmarkAnalytics {
    public static final String SYMBOL="SPY";
    private BenchmarkAnalytics(){}
    public record Pair(long tick,double portfolioReturn,double benchmarkReturn){}
    public record Metrics(int observations,Long fromTick,Long toTick,Double portfolioCumulative,Double benchmarkCumulative,
                          Double excessReturn,Double relativeWealthReturn,Double meanActiveReturn,
                          Double trackingError,Double informationRatio,Double beta,Double correlation,Double alpha){}

    public static Metrics summarize(List<Pair> pairs){
        validate(pairs);
        int n=pairs.size();
        if(n==0)return new Metrics(0,null,null,null,null,null,null,null,null,null,null,null,null);
        double portfolio=1,benchmark=1,meanP=0,meanB=0;
        var active=new ArrayList<Double>();
        for(var pair:pairs){
            portfolio*=1+pair.portfolioReturn();benchmark*=1+pair.benchmarkReturn();
            meanP+=pair.portfolioReturn()/n;meanB+=pair.benchmarkReturn()/n;
            active.add(pair.portfolioReturn()-pair.benchmarkReturn());
        }
        double meanActive=meanP-meanB;
        Double tracking=n>=2?PortfolioMath.sampleVolatility(active):null;
        Double information=tracking!=null&&tracking>0?meanActive/tracking:null;
        Double beta=null,correlation=null,alpha=null;
        if(n>=2){
            double covariance=0,varP=0,varB=0;
            for(var pair:pairs){
                double dp=pair.portfolioReturn()-meanP,db=pair.benchmarkReturn()-meanB;
                covariance+=dp*db;varP+=dp*dp;varB+=db*db;
            }
            if(varB>0){beta=covariance/varB;alpha=meanP-beta*meanB;}
            if(varB>0&&varP>0)correlation=Math.max(-1,Math.min(1,covariance/Math.sqrt(varP*varB)));
        }
        double relative=portfolio/benchmark-1;
        return new Metrics(n,pairs.getFirst().tick(),pairs.getLast().tick(),portfolio-1,benchmark-1,
            portfolio-benchmark,Double.isFinite(relative)?relative:null,meanActive,tracking,information,beta,correlation,alpha);
    }
    static void validate(List<Pair> pairs){
        if(pairs==null||pairs.size()>300)throw new IllegalArgumentException("Expected at most 300 paired returns");
        long previous=0;
        for(var p:pairs){
            if(p==null||p.tick()<1||(previous!=0&&p.tick()!=previous+1)||
               !Double.isFinite(p.portfolioReturn())||p.portfolioReturn()< -1||p.portfolioReturn()>1||
               !Double.isFinite(p.benchmarkReturn())||p.benchmarkReturn()<= -1||p.benchmarkReturn()>1)
                throw new IllegalArgumentException("Invalid or noncontiguous paired returns");
            previous=p.tick();
        }
    }
}
