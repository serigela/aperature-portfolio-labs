package com.aperture.domain;

import java.util.List;

/** Drawdown magnitude and duration measured in retained observation intervals. */
public final class DrawdownAnalytics {
    private DrawdownAnalytics() {}
    public record Summary(double currentDrawdown, double maximumDrawdown, int underwaterTicks,
                          int longestUnderwaterTicks, Integer peakIndex, Integer troughIndex) {}
    public static Summary summarize(List<Long> equity) {
        long peak=0; int peakIndex=0,underwater=0,longest=0;
        Integer worstPeak=null,worstTrough=null;
        double current=0,max=0;
        for(int i=0;i<equity.size();i++){
            long value=equity.get(i);
            if(value<0)throw new IllegalArgumentException("Negative marked equity");
            if(value>=peak){peak=value;peakIndex=i;underwater=0;current=0;}
            else{
                current=(peak-value)/(double)peak;
                longest=Math.max(longest,++underwater);
                if(current>max){max=current;worstPeak=peakIndex;worstTrough=i;}
            }
        }
        return new Summary(current,max,underwater,longest,worstPeak,worstTrough);
    }
}
