package com.aperture.service;

import com.aperture.domain.JournalEvent;
import com.aperture.domain.LimitOrder;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import static com.aperture.domain.PortfolioMath.Side.buy;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:eventjournal;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false","aperture.reconciliation.enabled=false"
})
class EventJournalIntegrationTest {
    @Autowired PortfolioService portfolio;
    @Autowired JdbcTemplate db;
    @Autowired EventJournal journal;
    @Autowired TransactionTemplate tx;
    @BeforeEach void reset(){portfolio.reset();db.update("DELETE FROM financial_event");}
    private int count(String type,String request){
        return db.queryForObject("SELECT COUNT(*) FROM financial_event WHERE event_type=? AND request_id=?",Integer.class,type,request);
    }
    @Test void databaseRejectsMissingSequenceAndOversizedQuantity(){
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            ()->db.update("INSERT INTO financial_event(event_type,occurred_at) VALUES ('DEMO_RESET',1)"));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            ()->db.update("""
                INSERT INTO financial_event(event_type,request_id,symbol,side,quantity,price_cents,ledger_seq,occurred_at)
                VALUES ('FILL_EXECUTED','invalid','AAPL','buy',100001,10,1,1)
                """));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM financial_event",Integer.class));
    }
    @Test void journalAndFinancialRowsRollBackTogether(){
        var before=portfolio.snapshot(false);
        assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(status->{
            portfolio.execute(new PortfolioService.Order("rolled-back","AAPL",buy,1,null));
            assertEquals(1,count("FILL_EXECUTED","rolled-back"));
            throw new IllegalStateException("Simulated rollback");
        }));
        assertEquals(before,portfolio.snapshot(false));
        assertEquals(0,count("FILL_EXECUTED","rolled-back"));
        assertTrue(portfolio.reconcile().reconciled());
        assertThrows(org.springframework.transaction.IllegalTransactionStateException.class,
            ()->journal.append(JournalEvent.Draft.reset(0,1)));
    }
    @Test void descendingInspectionDoesNotDuplicateWhenNewEventsArrive(){
        for(int i=0;i<3;i++)portfolio.execute(new PortfolioService.Order("recent-"+i,"AAPL",buy,1,null));
        var first=journal.recent(null,2,null);
        assertEquals(java.util.List.of("recent-2","recent-1"),first.items().stream().map(JournalEvent::requestId).toList());
        portfolio.execute(new PortfolioService.Order("recent-new","AAPL",buy,1,null));
        var older=journal.recent(first.nextBeforeId(),2,null);
        assertEquals(java.util.List.of("recent-0"),older.items().stream().map(JournalEvent::requestId).toList());
        assertNull(older.nextBeforeId());
    }
    @Test void ascendingReplaySupportsStableBoundedCursorAndTypeFilter(){
        portfolio.execute(new PortfolioService.Order("replay-a","AAPL",buy,1,null));
        portfolio.placeLimit(new LimitOrder.Request("replay-limit","AAPL",buy,1,1));
        portfolio.execute(new PortfolioService.Order("replay-b","AAPL",buy,1,null));
        var first=journal.replay(0,1,null);
        assertTrue(first.hasMore());
        var next=journal.replay(first.nextAfterId(),2,null);
        assertFalse(next.hasMore());
        assertEquals(java.util.List.of("replay-limit","replay-b"),next.items().stream().map(JournalEvent::requestId).toList());
        assertEquals(2,journal.replay(0,200,JournalEvent.Type.FILL_EXECUTED).items().size());
        assertEquals(next.nextAfterId(),journal.replay(next.nextAfterId(),1,null).nextAfterId());
        assertThrows(IllegalArgumentException.class,()->journal.replay(-1,1,null));
        assertThrows(IllegalArgumentException.class,()->journal.replay(0,201,null));
    }
    @Test void replayHighWaterExcludesLaterEventsEvenAcrossPages(){
        portfolio.execute(new PortfolioService.Order("frozen-a","AAPL",buy,1,null));
        portfolio.execute(new PortfolioService.Order("frozen-b","AAPL",buy,1,null));
        long through=journal.recent(null,1,null).items().getFirst().eventId();
        var page=journal.replay(0,1,null,through);
        assertTrue(page.hasMore());
        portfolio.execute(new PortfolioService.Order("frozen-c","AAPL",buy,1,null));
        var next=journal.replay(page.nextAfterId(),1,null,through);
        assertEquals("frozen-b",next.items().getFirst().requestId());
        assertFalse(next.hasMore());
        assertTrue(journal.replay(through,1,null,through).items().isEmpty());
        assertThrows(IllegalArgumentException.class,()->journal.replay(through,1,null,through-1));
    }
    @Test void resetPreservesEventIdsAndDistinguishesReusedOrderIds(){
        var request=new PortfolioService.Order("reused","AAPL",buy,1,null);
        portfolio.execute(request);
        portfolio.reset();
        portfolio.execute(request);
        assertEquals(java.util.List.of("FILL_EXECUTED","DEMO_RESET","FILL_EXECUTED"),
            db.queryForList("SELECT event_type FROM financial_event ORDER BY event_id",String.class));
        assertEquals(2,count("FILL_EXECUTED","reused"));
    }
    @Test void matcherRecordsFillBeforeTerminalEventAndRejectedOrdersHaveNoFill(){
        var fill=new LimitOrder.Request("journal-match","AAPL",buy,1,1000000);
        var reject=new LimitOrder.Request("journal-no-cash","AAPL",buy,100000,1000000);
        portfolio.placeLimit(fill);portfolio.placeLimit(reject);
        portfolio.tick();portfolio.tick();
        assertEquals(1,count("FILL_EXECUTED",fill.id()));
        assertEquals(1,count("LIMIT_FILLED",fill.id()));
        assertEquals(1,count("LIMIT_REJECTED",reject.id()));
        assertEquals(0,count("FILL_EXECUTED",reject.id()));
        assertEquals(java.util.List.of("LIMIT_SUBMITTED","FILL_EXECUTED","LIMIT_FILLED"),
            db.queryForList("SELECT event_type FROM financial_event WHERE request_id=? ORDER BY event_id",String.class,fill.id()));
        assertTrue(portfolio.reconcile().reconciled());
    }
    @Test void repeatedSubmitAndCancelEmitOnlyOneEventEach(){
        var req=new LimitOrder.Request("journal-limit","AAPL",buy,1,1);
        assertEquals(portfolio.placeLimit(req),portfolio.placeLimit(req));
        assertEquals(portfolio.cancelLimit(req.id()),portfolio.cancelLimit(req.id()));
        assertEquals(1,count("LIMIT_SUBMITTED",req.id()));
        assertEquals(1,count("LIMIT_CANCELLED",req.id()));
        assertEquals(0,count("FILL_EXECUTED",req.id()));
    }
    @Test void fillAndIdempotentRetryCreateOneEventWithActualPrice(){
        var order=new PortfolioService.Order("journal-fill","AAPL",buy,2,null);
        var fill=portfolio.execute(order);
        assertEquals(fill,portfolio.execute(order));
        assertEquals(1,count("FILL_EXECUTED",order.id()));
        assertEquals(fill.price(),db.queryForObject("SELECT price_cents FROM financial_event WHERE request_id=?",Long.class,order.id()).longValue());
        assertEquals(fill.seq(),db.queryForObject("SELECT ledger_seq FROM financial_event WHERE request_id=?",Long.class,order.id()).longValue());
        assertThrows(IllegalArgumentException.class,()->portfolio.execute(new PortfolioService.Order("journal-reject","AAPL",buy,100000,null)));
        assertEquals(0,count("FILL_EXECUTED","journal-reject"));
    }
}
