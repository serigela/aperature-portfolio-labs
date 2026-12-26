package com.aperture.service;

import com.aperture.domain.LimitOrder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static com.aperture.domain.PortfolioMath.Side.buy;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:limit-audit;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
@AutoConfigureMockMvc
class LimitOrderAuditApiTest {
    @Autowired PortfolioService portfolio;
    @Autowired MockMvc mvc;
    @Test void paginationAndAuditRemainConsistentAcrossTerminalStates() throws Exception{
        portfolio.reset();
        portfolio.placeLimit(new LimitOrder.Request("keep-open","AAPL",buy,1,1));
        portfolio.placeLimit(new LimitOrder.Request("cancelled","AAPL",buy,1,1));
        portfolio.cancelLimit("cancelled");
        portfolio.placeLimit(new LimitOrder.Request("filled","AAPL",buy,1,1000000));
        portfolio.tick();
        var page=portfolio.limitPage(null,2,null);
        assertEquals(2,page.items().size());assertNotNull(page.nextBeforeSeq());
        assertEquals("keep-open",portfolio.limitPage(page.nextBeforeSeq(),2,null).items().getFirst().id());
        mvc.perform(get("/api/limit-orders/audit")).andExpect(status().isOk())
            .andExpect(jsonPath("$.reconciled").value(true)).andExpect(jsonPath("$.orders").value(3))
            .andExpect(jsonPath("$.open").value(1)).andExpect(jsonPath("$.filled").value(1))
            .andExpect(jsonPath("$.cancelled").value(1));
        assertTrue(portfolio.reconcile().reconciled());
    }
}
