package com.aperture.service;

import com.aperture.domain.LimitOrder;
import com.aperture.domain.ReconciliationCheck;
import com.aperture.domain.PortfolioMath.Side;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:reconciliation_check;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "aperture.feed-enabled=false","aperture.reconciliation-ms=3600000"
})
class ReconciliationCheckTest {
    @Autowired PortfolioService portfolio;
    @Autowired JdbcTemplate db;
    @Autowired ReconciliationMonitor monitor;
    @BeforeEach void reset(){portfolio.reset();}

    @Test void capturesBothAuditsAtOneAccountVersionWithoutMutation(){
        portfolio.placeLimit(new LimitOrder.Request("limit", "AAPL", Side.buy,1,1));
        var before=portfolio.snapshot();
        var result=portfolio.reconciliationCheck();
        assertEquals(ReconciliationCheck.Outcome.PASS,result.outcome());
        assertEquals(before.tick(),result.asOfTick());
        assertEquals(before.seq(),result.asOfSeq());
        assertEquals(6L,result.fillCount().longValue());
        assertEquals(1L,result.orderCount().longValue());
        assertEquals(before,portfolio.snapshot());
    }
    @Test void reportsAccountingMismatchSeparatelyFromOrderBook(){
        db.update("UPDATE account SET cash=cash+1 WHERE id=1");
        var result=portfolio.reconciliationCheck();
        assertEquals(ReconciliationCheck.Outcome.MISMATCH,result.outcome());
        assertEquals(Boolean.FALSE,result.ledgerReconciled());
        assertEquals(Boolean.TRUE,result.ordersReconciled());
    }
    @Test void committedDemoResetInvalidatesCachedObservation(){
        monitor.check();
        assertEquals(ReconciliationMonitor.Status.PASS,monitor.view().observation().status());
        portfolio.reset();
        assertEquals(ReconciliationMonitor.Status.NOT_RUN,monitor.view().observation().status());
    }
    @Test void refusesToClaimSuccessAboveReplayBudget(){
        db.update("UPDATE account SET seq=? WHERE id=1",ReconciliationCheck.MAX_FILLS+1);
        var result=portfolio.reconciliationCheck();
        assertEquals(ReconciliationCheck.Outcome.CAPACITY,result.outcome());
        assertNull(result.ledgerReconciled());
        assertNull(result.fillCount());
    }
}
