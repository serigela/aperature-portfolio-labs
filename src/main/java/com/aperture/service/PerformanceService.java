package com.aperture.service;

import com.aperture.domain.*;
import java.util.*;
import org.springframework.stereotype.Service;

/** Computes analytics from one compact, transactionally consistent portfolio snapshot. */
@Service
public class PerformanceService {
    private final PortfolioService portfolio;
    public PerformanceService(PortfolioService portfolio){this.portfolio=portfolio;}
    public record Report(long asOfTick,long asOfSeq,long equityCents,ReturnAnalytics.Summary returns,
        List<RollingPerformance.Window> windows,DrawdownAnalytics.Summary drawdown,
        ConcentrationAnalytics.Summary instrumentConcentration,ConcentrationAnalytics.Summary sectorConcentration) {}

    public Report report(){
        var s=portfolio.snapshot(false);
        var values=new ArrayList<Long>();var sectors=new TreeMap<String,Long>();
        values.add(s.cash());
        long equity=s.cash();
        for(var instrument:Instrument.UNIVERSE){
            var position=s.positions().get(instrument.symbol());
            if(position==null)continue;
            long marked=Math.multiplyExact(position.qty(),s.quotes().get(instrument.symbol()));
            values.add(marked);
            sectors.merge(instrument.sector(),marked,Math::addExact);
            equity=Math.addExact(equity,marked);
        }
        var sectorValues=new ArrayList<>(sectors.values());
        sectorValues.add(s.cash());
        return new Report(s.tick(),s.seq(),equity,ReturnAnalytics.summarize(s.returns()),
            RollingPerformance.windows(s.returns()),
            DrawdownAnalytics.summarize(s.history().stream().map(PortfolioService.Snapshot::value).toList()),
            ConcentrationAnalytics.summarize(values),ConcentrationAnalytics.summarize(sectorValues));
    }
}
