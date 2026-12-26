package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static com.aperture.domain.PortfolioMath.Side.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:executionreport;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
@AutoConfigureMockMvc
class ExecutionReportApiTest {
    @Autowired PortfolioService portfolio;
    @Autowired MockMvc mvc;
    @Test void reportAndExportRespectFiltersAndNeverWrite() throws Exception{
        portfolio.reset();
        var purchase=portfolio.execute(new PortfolioService.Order("report-buy","AAPL",buy,1,null));
        var sale=portfolio.execute(new PortfolioService.Order("report-sell","AAPL",sell,1,null));
        var before=portfolio.snapshot();
        String range="?symbol=AAPL&fromSeq="+purchase.seq()+"&toSeq="+sale.seq();
        mvc.perform(get("/api/executions/report"+range)).andExpect(status().isOk())
            .andExpect(jsonPath("$.report.totals.executions").value(2))
            .andExpect(jsonPath("$.report.totals.buyNotional").value(purchase.total()))
            .andExpect(jsonPath("$.report.totals.realizedPnl").value(sale.realized()));
        mvc.perform(get("/api/executions/export"+range+"&side=sell")).andExpect(status().isOk())
            .andExpect(header().string("Content-Disposition",containsString("aperture-executions.csv")))
            .andExpect(content().string(containsString("report-sell")))
            .andExpect(content().string(org.hamcrest.Matchers.not(containsString("report-buy"))));
        assertEquals(before,portfolio.snapshot());assertTrue(portfolio.reconcile().reconciled());
    }
    @Test void invalidRangeAndUnknownSymbolReject() throws Exception {
        mvc.perform(get("/api/executions/report?fromSeq=2&toSeq=1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/executions/export?symbol=UNKNOWN")).andExpect(status().isBadRequest());
    }
}
