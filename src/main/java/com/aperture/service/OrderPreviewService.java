package com.aperture.service;

import com.aperture.domain.*;
import org.springframework.stereotype.Service;

/** Preview a trade against one consistent captured mark without mutating account or ledger. */
@Service
public class OrderPreviewService {
    private final PortfolioService portfolio;
    public OrderPreviewService(PortfolioService portfolio){this.portfolio=portfolio;}
    public record Preview(long asOfTick,long asOfSeq,String symbol,PortfolioMath.Side side,long quantity,OrderPreview.Result result){}
    public Preview preview(String symbol,PortfolioMath.Side side,long quantity){
        var instrument=Instrument.UNIVERSE.stream().filter(i->i.symbol().equals(symbol)).findFirst()
            .orElseThrow(()->new IllegalArgumentException("Unknown instrument"));
        if(side==null)throw new IllegalArgumentException("Invalid order side");
        var s=portfolio.snapshot(false);
        long equity=s.cash(),sector=0;
        for(var asset:Instrument.UNIVERSE){
            var p=s.positions().get(asset.symbol());
            if(p==null)continue;
            long value=Math.multiplyExact(p.qty(),s.quotes().get(asset.symbol()));
            equity=Math.addExact(equity,value);
            if(asset.sector().equals(instrument.sector()))sector=Math.addExact(sector,value);
        }
        var result=OrderPreview.calculate(s.cash(),equity,sector,
            s.positions().getOrDefault(symbol,new PortfolioMath.Position(0,0)),side,quantity,s.quotes().get(symbol));
        return new Preview(s.tick(),s.seq(),symbol,side,quantity,result);
    }
}
