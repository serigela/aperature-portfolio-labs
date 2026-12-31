package com.aperture.service;
import com.aperture.domain.LimitOrder;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import static com.aperture.domain.PortfolioMath.Side.buy;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:eventprojection;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false","aperture.reconciliation-enabled=false"})
class EventProjectionIntegrationTest {
    @Autowired PortfolioService portfolio;
    @Autowired EventProjectionService consumer;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;
    @BeforeEach void reset(){
        portfolio.reset();db.update("DELETE FROM financial_event");
        db.update("DELETE FROM event_projection");db.update("INSERT INTO event_projection(id) VALUES (1)");
    }
    @Test void competingWorkersProcessEachEventOnce() throws Exception{
        for(int i=0;i<5;i++)portfolio.execute(new PortfolioService.Order("parallel-"+i,"AAPL",buy,1,null));
        try(var pool=java.util.concurrent.Executors.newFixedThreadPool(2)){
            var gate=new java.util.concurrent.CountDownLatch(1);
            var first=pool.submit(()->{gate.await();return consumer.advance(3);});
            var second=pool.submit(()->{gate.await();return consumer.advance(3);});
            gate.countDown();
            assertEquals(5,first.get(10,java.util.concurrent.TimeUnit.SECONDS).processedInBatch()+
                second.get(10,java.util.concurrent.TimeUnit.SECONDS).processedInBatch());
        }
        assertEquals(5,consumer.status().totals().buyFills());assertTrue(consumer.audit().reconciled());
    }
    @Test void inspectionAuditsExactlyTheReportedCheckpoint(){
        portfolio.execute(new PortfolioService.Order("inspect-one","AAPL",buy,1,null));
        consumer.advance(1);
        portfolio.execute(new PortfolioService.Order("inspect-two","AAPL",buy,1,null));
        var inspection=consumer.inspect();
        assertEquals(inspection.status().totals(),inspection.audit().stored());
        assertTrue(inspection.audit().reconciled());
        assertEquals(1,inspection.status().pendingCount());
    }
    @Test void rollbackLeavesCheckpointAndTotalsUnchanged(){
        portfolio.execute(new PortfolioService.Order("rolled-projection","AAPL",buy,1,null));
        var before=consumer.status();
        assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(status->{
            assertEquals(1,consumer.advance(1).processedInBatch());
            throw new IllegalStateException("Simulate worker crash");
        }));
        assertEquals(before,consumer.status());
        assertEquals(1,consumer.advance(1).processedInBatch());
        assertTrue(consumer.audit().reconciled());
    }
    @Test void independentAuditDetectsTamperingAndIgnoresPendingEvents(){
        portfolio.execute(new PortfolioService.Order("audit-one","AAPL",buy,1,null));
        consumer.advance(1);
        portfolio.execute(new PortfolioService.Order("audit-pending","AAPL",buy,1,null));
        assertTrue(consumer.audit().reconciled());
        db.update("UPDATE event_projection SET buy_notional=buy_notional+1 WHERE id=1");
        assertFalse(consumer.audit().reconciled());
        assertEquals(1,consumer.status().pendingCount());
    }
    @Test void statusCountsActualUnprocessedRowsNotIdentityGaps(){
        portfolio.execute(new PortfolioService.Order("status-a","AAPL",buy,1,null));
        portfolio.execute(new PortfolioService.Order("status-b","AAPL",buy,1,null));
        var before=consumer.status();
        assertEquals(2,before.pendingCount());assertEquals(0,before.totals().cursor());
        assertNotNull(before.oldestPendingEventId());assertNotNull(before.oldestPendingOccurredAt());
        consumer.advance(1);
        var midway=consumer.status();
        assertEquals(1,midway.pendingCount());assertEquals(before.latestEventId(),midway.latestEventId());
        assertEquals(midway.latestEventId(),midway.oldestPendingEventId().longValue());
        consumer.advance(10);
        var after=consumer.status();assertEquals(0,after.pendingCount());assertEquals(after.latestEventId(),after.totals().cursor());
        assertNull(after.oldestPendingEventId());assertNull(after.oldestPendingOccurredAt());
    }
    @Test void boundedReplayAdvancesAtomicallyAndRetriesDoNotDuplicate(){
        var fill=portfolio.execute(new PortfolioService.Order("p-fill","AAPL",buy,2,null));
        portfolio.placeLimit(new LimitOrder.Request("p-limit","AAPL",buy,1,1));
        var p=consumer.advance(1);
        assertEquals(1,p.processedInBatch());assertTrue(p.hasMore());
        assertEquals(fill.total(),p.totals().buyNotionalCents());
        var next=consumer.advance(1);
        assertEquals(1,next.totals().submitted());assertFalse(next.hasMore());
        var retry=consumer.advance(200);
        assertEquals(0,retry.processedInBatch());assertEquals(next.totals(),retry.totals());
        assertThrows(IllegalArgumentException.class,()->consumer.advance(201));
    }
}
