package com.aperture.domain;

import java.util.Collection;

/** Herfindahl concentration for nonnegative buckets, including cash if passed by the caller. */
public final class ConcentrationAnalytics {
    private ConcentrationAnalytics() {}
    public record Summary(double hhi, double effectiveBuckets, double largestWeight, int nonzeroBuckets) {}
    public static Summary summarize(Collection<Long> values){
        long sum=0;
        for(long value:values){
            if(value<0)throw new IllegalArgumentException("Negative exposure");
            sum=Math.addExact(sum,value);
        }
        if(sum==0)return new Summary(0,0,0,0);
        double hhi=0,largest=0;int count=0;
        for(long v:values)if(v>0){
            double w=v/(double)sum;
            hhi+=w*w;largest=Math.max(largest,w);count++;
        }
        return new Summary(hhi,1/hhi,largest,count);
    }
}
