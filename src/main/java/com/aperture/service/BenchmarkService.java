package com.aperture.service;

import com.aperture.domain.*;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class BenchmarkService {
    private final PortfolioService portfolio;
    public BenchmarkService(PortfolioService portfolio){this.portfolio=portfolio;}
    public record Report(String symbol,long asOfTick,long asOfSeq,BenchmarkAnalytics.Metrics metrics,List<BenchmarkSeries.Point> points){}
    public Report report(){
        var s=portfolio.benchmarkSample();
        return new Report(BenchmarkAnalytics.SYMBOL,s.tick(),s.seq(),BenchmarkAnalytics.summarize(s.pairs()),BenchmarkSeries.normalize(s.pairs()));
    }
}
