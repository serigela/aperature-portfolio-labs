package com.aperture.service;

import com.aperture.domain.LimitOrder;
import com.aperture.domain.PortfolioMath.Side;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:ownership;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "aperture.feed-enabled=false","aperture.reconciliation-enabled=false"})
class AccountOwnershipIntegrationTest {
    @Autowired PortfolioService portfolio;
    @Autowired JdbcTemplate db;
    @Autowired EventProjectionService consumer;

    @Test void generatedRowsHaveExplicitLocalOwnershipAndResetRetainsJournal(){
        portfolio.reset();
        portfolio.execute(new PortfolioService.Order("scope-buy","AAPL",Side.buy,1,null));
        portfolio.placeLimit(new LimitOrder.Request("scope-limit","AAPL",Side.buy,1,1));
        portfolio.tick();
        for(String table : new String[]{"portfolio_position","trade_fill","equity_snapshot","benchmark_tick","limit_order","financial_event","event_projection"}){
            assertTrue(db.queryForObject("SELECT COUNT(*) FROM "+table+" WHERE account_id=1",Integer.class)>0,table);
            assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM "+table+" WHERE account_id<>1",Integer.class),table);
        }
        int events=db.queryForObject("SELECT COUNT(*) FROM financial_event WHERE account_id=1",Integer.class);
        portfolio.reset();
        assertEquals(events+1,db.queryForObject("SELECT COUNT(*) FROM financial_event WHERE account_id=1",Integer.class));
        while(consumer.advance(200).hasMore()){}
        assertTrue(consumer.audit().reconciled());
        assertTrue(portfolio.reconcile().reconciled());
    }

    @Test void databaseRejectsUnprovisionedScope(){
        assertThrows(DataIntegrityViolationException.class,()->db.update("UPDATE event_projection SET account_id=2 WHERE id=1"));
        assertThrows(DataIntegrityViolationException.class,()->db.update("INSERT INTO account_scope(id) VALUES (2)"));
    }
}
