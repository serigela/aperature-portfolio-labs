package com.aperture.service;

import com.aperture.domain.LimitOrder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.util.concurrent.*;
import static com.aperture.domain.PortfolioMath.Side.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:limitconcurrency;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
class LimitOrderConcurrencyTest {
    @Autowired PortfolioService portfolio;
    @Autowired LimitOrderBook book;
    @Test void orderBookWritesRequireAnExistingTransaction(){
        var request=new LimitOrder.Request("guarded","AAPL",buy,1,100);
        assertThrows(org.springframework.transaction.IllegalTransactionStateException.class,()->book.insert(request,0));
        assertThrows(org.springframework.transaction.IllegalTransactionStateException.class,
            ()->book.finish("guarded",LimitOrder.Status.CANCELLED,null,"Cancelled"));
        assertThrows(org.springframework.transaction.IllegalTransactionStateException.class,book::clear);
    }
    @Test void concurrentPlacementIsIdempotentAndMarketIdsCannotCollide() throws Exception {
        portfolio.reset();
        var req=new LimitOrder.Request("duplicate-limit","AAPL",buy,1,1000000);
        try(var pool=Executors.newFixedThreadPool(2)){
            var gate=new CountDownLatch(1);
            var a=pool.submit(()->{gate.await();return portfolio.placeLimit(req);});
            var b=pool.submit(()->{gate.await();return portfolio.placeLimit(req);});
            gate.countDown();assertEquals(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS));
        }
        assertEquals(1,portfolio.limitPage(null,50,null).items().size());
        assertThrows(PortfolioService.OrderConflict.class,()->portfolio.placeLimit(new LimitOrder.Request(req.id(),"AAPL",buy,2,1000000)));
        assertThrows(PortfolioService.OrderConflict.class,()->portfolio.execute(new PortfolioService.Order(req.id(),"AAPL",buy,1,null)));
    }
    @Test void fifoMatchingRevalidatesInventoryAfterEarlierOrder(){
        portfolio.reset();long held=portfolio.snapshot().positions().get("AAPL").qty();
        portfolio.placeLimit(new LimitOrder.Request("first","AAPL",sell,held,1));
        portfolio.placeLimit(new LimitOrder.Request("second","AAPL",sell,1,1));
        portfolio.tick();
        assertEquals(LimitOrder.Status.FILLED,portfolio.limitOrder("first").status());
        assertEquals(LimitOrder.Status.REJECTED,portfolio.limitOrder("second").status());
        assertTrue(portfolio.reconcile().reconciled());
    }
}
