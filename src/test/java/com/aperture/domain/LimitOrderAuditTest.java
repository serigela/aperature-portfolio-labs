package com.aperture.domain;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.aperture.domain.LimitOrder.Status.*;
import static com.aperture.domain.PortfolioMath.Side.*;

class LimitOrderAuditTest {
    private LimitOrder.View order(String id,LimitOrder.Status status,Long fill){
        return new LimitOrder.View(id,1,"AAPL",buy,2,100,status,0,0,0,fill,null);
    }
    @Test void recognizesMatchedFillAtBetterPrice(){
        var r=LimitOrderAudit.reconcile(List.of(order("a",FILLED,7L),order("b",CANCELLED,null)),
            List.of(new LimitOrderAudit.Fill("a",7,"AAPL",buy,2,99)));
        assertTrue(r.reconciled());assertEquals(1,r.filled());assertEquals(1,r.cancelled());
    }
    @Test void flagsMissingFillAndPriceWorseThanLimit(){
        var r=LimitOrderAudit.reconcile(List.of(order("a",FILLED,7L),order("b",FILLED,8L)),
            List.of(new LimitOrderAudit.Fill("a",7,"AAPL",buy,2,101)));
        assertFalse(r.reconciled());assertEquals(2,r.mismatchCount());
    }
}
