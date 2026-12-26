package com.aperture.domain;

import com.aperture.domain.PortfolioMath.Position;
import com.aperture.domain.PortfolioMath.Side;
import java.util.*;

/** Exact dry-run using the same accounting transition as execution; warnings are educational. */
public final class OrderPreview {
    private OrderPreview(){}
    public record Impact(long cashAfter,long quantityAfter,long basisAfter,long realizedPnl,
                         double cashWeightAfter,double positionWeightAfter,double sectorWeightAfter,List<String> warnings){}
    public record Result(long quoteCents,long cashBefore,long quantityBefore,long equityCents,long maximumQuantity,
                         Long notionalCents,boolean eligible,String reason,Impact impact){}

    public static Result calculate(long cash,long equity,long sectorValue,Position position,Side side,long qty,long price){
        long maximum=OrderConstraints.maximum(cash,position.qty(),price,side);
        if(equity<=0||sectorValue<0||sectorValue>equity)throw new IllegalArgumentException("Invalid marked exposure");
        if(!OrderConstraints.validQuantity(qty))
            return new Result(price,cash,position.qty(),equity,maximum,null,false,"Quantity must be 1–100000",null);
        long notional=Math.multiplyExact(qty,price);
        if(qty>maximum)
            return new Result(price,cash,position.qty(),equity,maximum,notional,false,
                side==Side.buy?"Insufficient simulated cash":"Not enough shares to sell",null);
        var fill=PortfolioMath.execute(cash,position,side,qty,price);
        long positionValue=Math.multiplyExact(fill.position().qty(),price);
        long nextSector=side==Side.buy?Math.addExact(sectorValue,notional):Math.subtractExact(sectorValue,notional);
        double cashWeight=fill.cash()/(double)equity, weight=positionValue/(double)equity, sectorWeight=nextSector/(double)equity;
        var warnings=new ArrayList<String>();
        if(weight>.25)warnings.add("POSITION_OVER_25_PERCENT");
        if(sectorWeight>.50)warnings.add("SECTOR_OVER_50_PERCENT");
        if(cashWeight<.05)warnings.add("CASH_UNDER_5_PERCENT");
        var impact=new Impact(fill.cash(),fill.position().qty(),fill.position().cost(),fill.realized(),
            cashWeight,weight,sectorWeight,List.copyOf(warnings));
        return new Result(price,cash,position.qty(),equity,maximum,notional,true,null,impact);
    }
}
