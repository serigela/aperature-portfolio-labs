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
    @Test void persistedEventsEnforceTheSameShapeAsDrafts(){
        assertThrows(IllegalArgumentException.class,()->new JournalEvent(0,JournalEvent.Type.DEMO_RESET,
            null,null,null,null,null,0L,null,null,1));
        assertThrows(IllegalArgumentException.class,()->new JournalEvent(1,JournalEvent.Type.LIMIT_FILLED,
            "r","AAPL",buy,1L,100L,null,1L,null,1));
        assertThrows(IllegalArgumentException.class,()->new JournalEvent(1,JournalEvent.Type.DEMO_RESET,
            "r",null,null,null,null,0L,null,null,1));
        assertDoesNotThrow(()->new JournalEvent(1,JournalEvent.Type.FILL_EXECUTED,
            "r","AAPL",buy,1L,100L,1L,null,null,1));
    }
    @Test void rejectsInconsistentLimitStatus(){
        var open=new LimitOrder.View("limit","x".length(),"AAPL",buy,1,500,LimitOrder.Status.OPEN,0,1,1,null,null);
        assertEquals(JournalEvent.Type.LIMIT_SUBMITTED,JournalEvent.Draft.limit(JournalEvent.Type.LIMIT_SUBMITTED,open).type());
        assertThrows(IllegalArgumentException.class,()->JournalEvent.Draft.limit(JournalEvent.Type.LIMIT_FILLED,open));
    }
}
