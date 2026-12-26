package com.aperture.domain;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.aperture.domain.PortfolioMath.Side.*;

class ExecutionReportTest {
    private ExecutionReport.Fill fill(long seq,String symbol,PortfolioMath.Side side,long qty,long price,long realized){
        return new ExecutionReport.Fill(seq,"id-"+seq,symbol,side,qty,price,qty*price,realized,0);
    }
    @Test void aggregatesNetCashAndWeightedPricesForFilteredSequence(){
        var r=ExecutionReport.summarize(List.of(fill(1,"AAPL",buy,2,101,0),fill(3,"AAPL",buy,1,105,0),
            fill(6,"AAPL",sell,1,120,17),fill(7,"MSFT",sell,2,30,-10)));
        assertEquals(4,r.totals().executions());
        assertEquals(307,r.totals().buyNotional());assertEquals(180,r.totals().sellNotional());
        assertEquals(487,r.totals().grossNotional());assertEquals(-127,r.totals().netCashFlow());
        assertEquals(7,r.totals().realizedPnl());
        assertEquals(.5,r.totals().profitableSellFrequency(),1e-12);
        assertEquals(102,r.symbols().getFirst().averageBuyPriceCents().longValue());
        assertNull(r.symbols().getLast().averageBuyPriceCents());
    }
    @Test void emptyAndAllBuyReportsDoNotInventSellFrequency(){
        assertNull(ExecutionReport.summarize(List.of()).totals().profitableSellFrequency());
        assertNull(ExecutionReport.summarize(List.of(fill(1,"AAPL",buy,1,100,0))).totals().profitableSellFrequency());
        var flat=ExecutionReport.summarize(List.of(fill(1,"AAPL",sell,1,100,0)));
        assertEquals(1,flat.totals().flatSells());
    }
    @Test void rejectsDuplicateSequencesAndInconsistentNotional(){
        var a=fill(1,"AAPL",buy,1,100,0);
        assertThrows(IllegalArgumentException.class,()->ExecutionReport.summarize(List.of(a,a)));
        assertThrows(IllegalArgumentException.class,()->ExecutionReport.summarize(List.of(new ExecutionReport.Fill(1,"id","AAPL",buy,2,100,1,0,0))));
    }
}
