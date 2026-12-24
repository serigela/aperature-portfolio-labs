package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import static com.aperture.domain.PortfolioMath.Side.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:accounting;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
@AutoConfigureMockMvc
class AccountingComparisonApiTest {
    @Autowired PortfolioService portfolio;
    @Autowired AccountingComparisonService accounting;
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;

    @Test void replaysSeedAndPartialExitWithoutMutatingAccount() throws Exception {
        portfolio.reset();
        portfolio.execute(new PortfolioService.Order("fifo-buy","AAPL",buy,3,null));
        portfolio.execute(new PortfolioService.Order("fifo-sell","AAPL",sell,2,null));
        var before=portfolio.snapshot();
        var comparison=accounting.compare();
        assertTrue(comparison.balancesMatch());
        assertEquals(before.seq(),comparison.asOfSeq());
        assertEquals(before.cash(),comparison.accounting().cash());
        assertEquals(before.realized(),comparison.accounting().averageCost().realized());
        assertEquals(comparison.accounting().fifo().totalPnl(),comparison.accounting().averageCost().totalPnl());
        mvc.perform(get("/api/accounting/comparison")).andExpect(status().isOk())
            .andExpect(jsonPath("$.balancesMatch").value(true))
            .andExpect(jsonPath("$.accounting.fillCount").value(before.seq()))
            .andExpect(jsonPath("$.accounting.rows[0].openLots").isArray());
        assertEquals(before,portfolio.snapshot());
        assertTrue(portfolio.reconcile().reconciled());
    }
    @Test void inconsistentMaterializedBalanceIsReportedRatherThanSilentlyTrusted() throws Exception {
        portfolio.reset();
        try {
            db.update("UPDATE account SET cash=cash+1 WHERE id=1");
            var comparison=accounting.compare();
            assertFalse(comparison.balancesMatch());
            assertTrue(comparison.discrepancies().contains("Replay cash differs from stored balance"));
            mvc.perform(get("/api/accounting/comparison")).andExpect(status().isOk())
                .andExpect(jsonPath("$.balancesMatch").value(false));
        } finally {
            portfolio.reset();
        }
    }
}
