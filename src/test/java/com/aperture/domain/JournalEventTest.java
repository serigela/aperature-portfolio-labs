package com.aperture.domain;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.aperture.domain.PortfolioMath.Side.buy;

class JournalEventTest {
    @Test void exactFillEnvelopeAndResetBoundary(){
        var fill=JournalEvent.Draft.fill("order-1","AAPL",buy,2,12345,7,42);
        assertEquals(12345L,fill.priceCents().longValue());
        assertEquals(7L,fill.ledgerSeq().longValue());
        assertNull(fill.orderSeq());
        var reset=JournalEvent.Draft.reset(6,43);
        assertNull(reset.requestId());
        assertEquals(6L,reset.ledgerSeq().longValue());
        assertThrows(IllegalArgumentException.class,()->JournalEvent.Draft.fill("bad","AAPL",buy,0,3,1,1));
    }
    @Test void rejectsInconsistentLimitStatus(){
        var open=new LimitOrder.View("limit","x".length(),"AAPL",buy,1,500,LimitOrder.Status.OPEN,0,1,1,null,null);
        assertEquals(JournalEvent.Type.LIMIT_SUBMITTED,JournalEvent.Draft.limit(JournalEvent.Type.LIMIT_SUBMITTED,open).type());
        assertThrows(IllegalArgumentException.class,()->JournalEvent.Draft.limit(JournalEvent.Type.LIMIT_FILLED,open));
    }
}
