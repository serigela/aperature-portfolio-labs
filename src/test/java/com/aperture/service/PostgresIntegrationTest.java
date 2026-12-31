package com.aperture.service;

import com.aperture.domain.PortfolioMath.Side;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="TEST_POSTGRES_URL",matches=".+")
@SpringBootTest(properties={
 "spring.datasource.url=${TEST_POSTGRES_URL:jdbc:h2:mem:unused}",
 "spring.datasource.username=${TEST_POSTGRES_USER:sa}",
 "spring.datasource.password=${TEST_POSTGRES_PASSWORD:}",
 "aperture.feed-enabled=false"
})
class PostgresIntegrationTest {
    @Autowired PortfolioService service;
    @Autowired JdbcTemplate db;
    @Autowired RiskProjectionService projections;
    @Autowired AccountingComparisonService accounting;
    @Autowired PerformanceService performance;
    @Autowired OrderPreviewService previews;
    @Autowired ExecutionReportService executionReports;
    @Autowired BenchmarkService benchmark;
    @Autowired EventJournal journal;
    @Autowired EventProjectionService consumer;
    @Test void postgresLookupAndFiniteReplayLeaveTheLedgerUnchanged(){
        service.reset();
        var fill=service.execute(new PortfolioService.Order("pg-execution-lookup","AAPL",Side.buy,1,null));
        long boundary=journal.recent(null,1,null).items().getFirst().eventId();
        service.execute(new PortfolioService.Order("pg-after-boundary","AAPL",Side.buy,1,null));
        var account=service.snapshot();
        assertEquals(fill,service.executionByRequestId(fill.id()).orElseThrow());
        assertTrue(service.executionByRequestId("pg-never-seen").isEmpty());
        assertTrue(journal.replay(boundary,50,null,boundary).items().isEmpty());
        assertEquals(account,service.snapshot());
    }
    @Test void postgresOwnershipBackfillAndResetRemainScoped(){
        service.reset();
        service.execute(new PortfolioService.Order("pg-scope","AAPL",Side.buy,1,null));
        for(String table : new String[]{"portfolio_position","trade_fill","equity_snapshot","benchmark_tick","limit_order","financial_event","event_projection"}){
            assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM "+table+" WHERE account_id<>1",Integer.class),table);
        }
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            ()->db.update("UPDATE event_projection SET account_id=2 WHERE id=1"));
        assertTrue(service.reconcile().reconciled());
    }
    @Test void postgresRejectsInvalidJournalLifecycle(){
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            ()->db.update("INSERT INTO financial_event(event_type,occurred_at) VALUES ('DEMO_RESET',1)"));
    }
    @Test void postgresProjectionCatchesUpAndPreservesLifetimeTotalsAcrossReset(){
        service.reset();
        while(consumer.advance(200).hasMore()){}
        var before=consumer.status().totals();
        var fill=service.execute(new PortfolioService.Order("pg-project","AAPL",Side.buy,1,null));
        service.reset();
        var batch=consumer.advance(10);
        assertEquals(2,batch.processedInBatch());
        assertEquals(before.buyNotionalCents()+fill.total(),batch.totals().buyNotionalCents());
        assertEquals(before.resets()+1,batch.totals().resets());
        assertEquals(batch.totals().cursor(),batch.totals().lastResetId());
        assertEquals(0,consumer.advance(10).processedInBatch());
        assertTrue(consumer.audit().reconciled());
    }
    @Test void migrationsAndConcurrentIdempotentOrders() throws Exception {
        service.reset();
        assertEquals(8, db.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success=true AND version IS NOT NULL",Integer.class));
        var before=service.snapshot();
        var prior=journal.recent(null,1,null).items().getFirst().eventId();
        var req=new PortfolioService.Order("postgres-retry","AAPL",Side.buy,1,null);
        try(var pool=Executors.newFixedThreadPool(2)){
            var gate=new CountDownLatch(1);
            var one=pool.submit(()->{gate.await();return service.execute(req);});
            var two=pool.submit(()->{gate.await();return service.execute(req);});
            gate.countDown();
            assertEquals(one.get(10,TimeUnit.SECONDS),two.get(10,TimeUnit.SECONDS));
        }
        assertEquals(before.seq()+1,service.snapshot().seq());
        assertTrue(service.reconcile().reconciled());
        assertEquals(1,service.ledger(null,50,"AAPL",Side.buy).items().stream().filter(t->t.id().equals("postgres-retry")).count());
        var events=journal.replay(prior,20,null);
        assertEquals(1,events.items().size());
        assertEquals(com.aperture.domain.JournalEvent.Type.FILL_EXECUTED,events.items().getFirst().type());
        assertEquals("postgres-retry",events.items().getFirst().requestId());
    }
    @Test void bootstrapReadsPostgresSnapshotWithoutMutatingLedger() {
        service.reset();
        for (int i=0; i<20; i++) service.tick();
        var before=service.snapshot();
        var projection=projections.project(3,500,21);
        assertEquals(20,projection.asOfTick());
        assertEquals(20,projection.distribution().observations());
        assertEquals(projection,projections.project(3,500,21));
        assertEquals(before,service.snapshot());
        assertTrue(service.reconcile().reconciled());
    }
    @Test void lotReplayMatchesMaterializedPostgresBalances() {
        service.reset();
        service.execute(new PortfolioService.Order("fifo-pg-buy","AAPL",Side.buy,5,null));
        service.execute(new PortfolioService.Order("fifo-pg-sell","AAPL",Side.sell,2,null));
        var before=service.snapshot();
        var comparison=accounting.compare();
        assertTrue(comparison.balancesMatch());
        assertEquals(before.seq(),comparison.asOfSeq());
        assertEquals(before.cash(),comparison.accounting().cash());
        assertEquals(before.realized(),comparison.accounting().averageCost().realized());
        assertEquals(comparison.accounting().fifo().totalPnl(),comparison.accounting().averageCost().totalPnl());
        assertEquals(before,service.snapshot());
        assertTrue(service.reconcile().reconciled());
    }
    @Test void performanceReportMatchesPostgresMarkAndDoesNotWrite() {
        service.reset();
        for(int i=0;i<10;i++)service.tick();
        var snapshot=service.snapshot();
        var r=performance.report();
        assertEquals(snapshot.tick(),r.asOfTick());
        assertEquals(service.risk().equity(),r.equityCents());
        assertEquals(10,r.returns().observations());
        assertNotNull(r.windows().getFirst().cumulativeReturn());
        assertEquals(snapshot,service.snapshot());
    }
    @Test void orderPreviewMatchesPostgresFillAndDoesNotAppendLedger() {
        service.reset();
        var before=service.snapshot();
        var p=previews.preview("AAPL",Side.sell,3);
        assertTrue(p.result().eligible());
        assertEquals(before,service.snapshot());
        var fill=service.execute(new PortfolioService.Order("pg-preview-sell","AAPL",Side.sell,3,p.result().quoteCents()));
        assertEquals(p.result().impact().realizedPnl(),fill.realized());
        assertEquals(p.result().impact().cashAfter(),service.snapshot().cash());
        assertEquals(before.seq()+1,service.snapshot().seq());
        assertTrue(service.reconcile().reconciled());
    }
    @Test void executionReportAndExportUsePostgresFilteredSnapshot(){
        service.reset();
        var buy=service.execute(new PortfolioService.Order("pg-report-buy","AAPL",Side.buy,1,null));
        var sell=service.execute(new PortfolioService.Order("pg-report-sell","AAPL",Side.sell,1,null));
        var before=service.snapshot();
        var filter=new com.aperture.domain.ExecutionFilter(buy.seq(),sell.seq(),"AAPL",Side.sell);
        var r=executionReports.report(filter);
        assertEquals(1,r.report().totals().executions());
        assertEquals(sell.total(),r.report().totals().sellNotional());
        assertEquals(sell.realized(),r.report().totals().realizedPnl());
        assertTrue(com.aperture.domain.ExecutionCsv.encode(executionReports.sample(filter).fills()).contains("pg-report-sell"));
        assertEquals(before,service.snapshot());
    }
    @Test void benchmarkMigrationAndPairedTicksWorkOnPostgres(){
        service.reset();
        var before=service.snapshot(false);
        service.tick();
        var after=service.snapshot(false);
        var pair=service.benchmarkSample().pairs().getFirst();
        long old=before.quotes().get("SPY"),price=after.quotes().get("SPY");
        assertEquals((price-old)/(double)old,pair.benchmarkReturn(),1e-12);
        assertEquals(after.returns().getFirst(),pair.portfolioReturn(),1e-12);
        assertEquals(1,benchmark.report().metrics().observations());
        assertEquals(after,service.snapshot(false));
        service.reset();assertEquals(0,benchmark.report().metrics().observations());
    }
    @Test void persistentLimitOrderLifecycleWorksOnPostgres(){
        service.reset();long seq=service.snapshot().seq();
        var req=new com.aperture.domain.LimitOrder.Request("pg-limit","AAPL",Side.buy,1,1000000);
        assertEquals(service.placeLimit(req),service.placeLimit(req));
        service.tick();
        var fill=service.limitOrder(req.id());
        assertEquals(com.aperture.domain.LimitOrder.Status.FILLED,fill.status());
        assertEquals(seq+1,fill.fillSeq().longValue());
        assertTrue(service.reconcile().reconciled());
        var latest=journal.recent(null,1,null).items().getFirst();
        assertEquals(com.aperture.domain.JournalEvent.Type.LIMIT_FILLED,latest.type());
        assertEquals(fill.fillSeq(),latest.ledgerSeq());
        service.reset();assertTrue(service.limitPage(null,50,null).items().isEmpty());
        assertEquals(com.aperture.domain.JournalEvent.Type.DEMO_RESET,journal.recent(null,1,null).items().getFirst().type());
    }
}
