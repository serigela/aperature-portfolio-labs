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

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:preview;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
@AutoConfigureMockMvc
class OrderPreviewApiTest {
    @Autowired PortfolioService portfolio;
    @Autowired OrderPreviewService previews;
    @Autowired MockMvc mvc;
    @Test void acceptedPreviewIsReadOnlyAndMatchesSubsequentFillAtSameQuote() throws Exception {
        portfolio.reset();
        var before=portfolio.snapshot();
        var p=previews.preview("AAPL",sell,2);
        assertTrue(p.result().eligible());assertEquals(before.seq(),p.asOfSeq());
        mvc.perform(get("/api/orders/preview?symbol=AAPL&side=sell&qty=2")).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.eligible").value(true))
            .andExpect(jsonPath("$.result.impact.realizedPnl").isNumber());
        assertEquals(before,portfolio.snapshot());
        var fill=portfolio.execute(new PortfolioService.Order("reviewed-sell","AAPL",sell,2,p.result().quoteCents()));
        assertEquals(p.result().impact().realizedPnl(),fill.realized());
        assertEquals(p.result().impact().cashAfter(),portfolio.snapshot().cash());
        assertTrue(portfolio.reconcile().reconciled());
    }
    @Test void rejectedPreviewAndMalformedQueriesAreDifferent() throws Exception {
        portfolio.reset();
        mvc.perform(get("/api/orders/preview?symbol=AAPL&side=sell&qty=100000")).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.eligible").value(false));
        mvc.perform(get("/api/orders/preview?symbol=UNKNOWN&side=buy&qty=1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/orders/preview?symbol=AAPL&side=wrong&qty=1")).andExpect(status().isBadRequest());
    }
}
