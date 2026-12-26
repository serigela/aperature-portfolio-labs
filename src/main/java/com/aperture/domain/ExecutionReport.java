package com.aperture.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import com.aperture.domain.PortfolioMath.Side;

/** Exact execution attribution over a filtered immutable fill sample. */
public final class ExecutionReport {
    private ExecutionReport(){}
    public record Fill(long seq,String id,String symbol,Side side,long quantity,long price,long notional,long realized,long time){}
    public record Totals(long executions,long buys,long sells,long buyNotional,long sellNotional,long grossNotional,
                         long netCashFlow,long realizedPnl,long profitableSells,long losingSells,long flatSells,Double profitableSellFrequency){}
    public record SymbolRow(String symbol,Totals totals,long boughtShares,long soldShares,Long averageBuyPriceCents,Long averageSellPriceCents){}
    public record Result(Totals totals,List<SymbolRow> symbols){}

    private static final class Accumulator {
        long buys,sells,buyNotional,sellNotional,buyShares,sellShares,pnl,positive,negative,flat;
        void add(Fill f){
            if(f.quantity()<1||f.price()<1||f.notional()!=Math.multiplyExact(f.quantity(),f.price())||f.side()==null)
                throw new IllegalArgumentException("Invalid fill economics");
            if(f.side()==Side.buy){
                if(f.realized()!=0)throw new IllegalArgumentException("Buy fill has realized P&L");
                buys++;buyNotional=Math.addExact(buyNotional,f.notional());buyShares=Math.addExact(buyShares,f.quantity());
            }else{
                sells++;sellNotional=Math.addExact(sellNotional,f.notional());sellShares=Math.addExact(sellShares,f.quantity());
                pnl=Math.addExact(pnl,f.realized());if(f.realized()>0)positive++;else if(f.realized()<0)negative++;else flat++;
            }
        }
        Totals totals(){
            return new Totals(buys+sells,buys,sells,buyNotional,sellNotional,Math.addExact(buyNotional,sellNotional),
                Math.subtractExact(sellNotional,buyNotional),pnl,positive,negative,flat,sells==0?null:positive/(double)sells);
        }
        SymbolRow row(String symbol){
            return new SymbolRow(symbol,totals(),buyShares,sellShares,average(buyNotional,buyShares),average(sellNotional,sellShares));
        }
    }
    private static Long average(long notional,long shares){
        return shares==0?null:BigDecimal.valueOf(notional).divide(BigDecimal.valueOf(shares),0,RoundingMode.HALF_UP).longValueExact();
    }
    public static Result summarize(List<Fill> fills){
        if(fills.size()>ExecutionFilter.MAX_MATCHES)throw new IllegalArgumentException("Execution report supports up to 25000 matching fills");
        var total=new Accumulator();var symbols=new TreeMap<String,Accumulator>();
        long previous=0;
        for(var f:fills){
            if(f.seq()<=previous||f.symbol()==null||f.symbol().isBlank())throw new IllegalArgumentException("Invalid fill sequence or symbol");
            previous=f.seq();
            total.add(f);symbols.computeIfAbsent(f.symbol(),key->new Accumulator()).add(f);
        }
        return new Result(total.totals(),symbols.entrySet().stream().map(e->e.getValue().row(e.getKey())).toList());
    }
}
