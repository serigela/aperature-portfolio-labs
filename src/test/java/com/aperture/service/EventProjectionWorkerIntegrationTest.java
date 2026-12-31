package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static com.aperture.domain.PortfolioMath.Side.buy;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:projectionworker;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "aperture.feed-enabled=false","aperture.reconciliation-enabled=false",
    "aperture.projection-worker-enabled=true","aperture.projection-worker-ms=3600000",
    "aperture.projection-worker-batch=2"
})
class EventProjectionWorkerIntegrationTest {
    @Autowired PortfolioService portfolio;
    @Autowired EventProjectionService consumer;
    @Autowired EventProjectionWorker worker;
    @Autowired JdbcTemplate db;

    @Test void workerAndManualAdvanceShareDurableCheckpointWithoutTradingSideEffects(){
        for(int i=0;i<3;i++)
            portfolio.execute(new PortfolioService.Order("worker-"+i,"AAPL",buy,1,null));
        var account=portfolio.snapshot();
        worker.process();
        assertEquals(2,worker.view().observation().processedInBatch().intValue());
        assertEquals(1,consumer.status().pendingCount());
        var manual=consumer.advance(2);
        assertEquals(1,manual.processedInBatch());
        worker.process();
        assertEquals(EventProjectionWorker.Outcome.IDLE,worker.view().observation().outcome());
        assertEquals(0,consumer.status().pendingCount());
        assertEquals(3,consumer.status().totals().buyFills());
        assertTrue(consumer.audit().reconciled());
        assertEquals(account,portfolio.snapshot());
        assertEquals(3,db.queryForObject("SELECT COUNT(*) FROM financial_event",Integer.class));
    }
}
