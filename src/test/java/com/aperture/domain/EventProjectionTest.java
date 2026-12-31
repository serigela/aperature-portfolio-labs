package com.aperture.domain;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.aperture.domain.JournalEvent.Type.*;
import static com.aperture.domain.PortfolioMath.Side.*;
class EventProjectionTest {
    private JournalEvent event(long id, JournalEvent.Type type, PortfolioMath.Side side,Long qty,Long price){
        return type==DEMO_RESET
            ?new JournalEvent(id,type,null,null,null,null,null,6L,null,null,1)
            :new JournalEvent(id,type,"r","AAPL",side,qty,price,1L,type==LIMIT_FILLED?1L:null,null,1);
    }
    @Test void countsOnlyActualFillsAndRetainsLifetimeTotalsAcrossReset(){
        var p=EventProjection.empty().apply(event(1,FILL_EXECUTED,buy,2L,101L))
            .apply(event(3,LIMIT_FILLED,buy,2L,500L))
            .apply(event(4,DEMO_RESET,null,null,null))
            .apply(event(7,FILL_EXECUTED,sell,1L,999L));
        assertEquals(7,p.cursor());assertEquals(4,p.processed());
        assertEquals(202,p.buyNotionalCents());assertEquals(999,p.sellNotionalCents());
        assertEquals(1,p.matched());assertEquals(4,p.lastResetId());
        assertThrows(IllegalArgumentException.class,()->p.apply(event(7,FILL_EXECUTED,buy,1L,1L)));
        assertThrows(ArithmeticException.class,()->p.apply(event(8,FILL_EXECUTED,buy,2L,Long.MAX_VALUE)));
    }
}
