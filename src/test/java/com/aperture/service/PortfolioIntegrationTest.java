package com.aperture.service;

import com.aperture.domain.PortfolioMath.Side;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:integration;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
class PortfolioIntegrationTest {
    @Autowired PortfolioService service;
    @Autowired JdbcTemplate db;
    @BeforeEach void reset(){service.reset();}
    @Test void ordersReconcileAndDuplicateDoesNotDebitTwice(){
        var before=service.snapshot();
        var req=new PortfolioService.Order("unique-a","AAPL",Side.buy,2,before.quotes().get("AAPL"));
        var fill=service.execute(req);
        assertEquals(fill,service.execute(req));
        var after=service.snapshot();
        assertEquals(before.cash()-fill.total(),after.cash());
        assertEquals(before.positions().get("AAPL").qty()+2,after.positions().get("AAPL").qty());
        assertEquals(before.transactions().size()+1,after.transactions().size());
        assertTrue(service.reconcile().reconciled());
        service.execute(new PortfolioService.Order("unique-b","AAPL",Side.sell,3,null));
        assertTrue(service.reconcile().reconciled());
        assertEquals(service.risk().equity(),service.snapshot().cash()+service.risk().exposure());
    }
    @Test void rejectionDoesNotChangeLedger(){
        var before=service.snapshot();
        assertThrows(IllegalArgumentException.class,()->service.execute(new PortfolioService.Order("reject","AAPL",Side.buy,100000,null)));
        assertThrows(PortfolioService.OrderConflict.class,()->service.execute(new PortfolioService.Order("stale","AAPL",Side.buy,1,1L)));
        assertEquals(before,service.snapshot());
        service.execute(new PortfolioService.Order("conflict","AAPL",Side.buy,1,null));
        assertThrows(PortfolioService.OrderConflict.class,()->service.execute(new PortfolioService.Order("conflict","MSFT",Side.buy,1,null)));
    }
    @Test void concurrentRetriesFillExactlyOnce() throws Exception {
        var before=service.snapshot();
        var req=new PortfolioService.Order("concurrent","SPY",Side.buy,1,null);
        try(var pool=Executors.newFixedThreadPool(2)){
            CountDownLatch start=new CountDownLatch(1);
            var a=pool.submit(()->{start.await();return service.execute(req);});
            var b=pool.submit(()->{start.await();return service.execute(req);});
            start.countDown();
            assertEquals(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS));
        }
        assertEquals(before.transactions().size()+1,service.snapshot().transactions().size());
        assertTrue(service.reconcile().reconciled());
    }
    @Test void detectsTamperAndResets(){
        db.update("UPDATE account SET cash=cash+1 WHERE id=1");
        assertFalse(service.reconcile().reconciled());
        service.reset();
        assertTrue(service.reconcile().reconciled());
    }
    @Test void auditReportsGapsAndImpossibleFills(){
        db.update("UPDATE trade_fill SET seq=99 WHERE seq=1");
        assertFalse(service.reconcile().reconciled());
        assertTrue(service.reconcile().discrepancies().stream().anyMatch(s->s.contains("Sequence gap")));
        service.reset();
        db.update("UPDATE trade_fill SET qty=100000 WHERE seq=1");
        var audit=service.reconcile();
        assertFalse(audit.reconciled());
        assertTrue(audit.discrepancies().stream().anyMatch(s->s.contains("Invalid ledger fill")));
    }
    @Test void simulatedFeedCanPause(){
        var initial=service.snapshot();
        service.setFeed(false,3.0);
        service.tick();
        assertEquals(initial.tick(),service.snapshot().tick());
        service.setFeed(true,1.0);
        service.tick();
        assertEquals(initial.tick()+1,service.snapshot().tick());
        assertEquals(initial.history().size()+1,service.snapshot().history().size());
    }
}
