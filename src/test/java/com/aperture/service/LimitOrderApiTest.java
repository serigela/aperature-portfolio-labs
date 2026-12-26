package com.aperture.service;

import com.aperture.domain.LimitOrder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static com.aperture.domain.PortfolioMath.Side.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:limitorder;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
@AutoConfigureMockMvc
class LimitOrderApiTest {
    @Autowired PortfolioService portfolio;
    @Autowired MockMvc mvc;
    @Test void openOrderFillsOnceAtNextActiveTickAndReconciles() throws Exception {
        portfolio.reset();var before=portfolio.snapshot();
        String body="{\"id\":\"limit-buy\",\"symbol\":\"AAPL\",\"side\":\"buy\",\"quantity\":1,\"limitPrice\":1000000}";
        mvc.perform(post("/api/limit-orders").contentType("application/json").content(body))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("OPEN"));
        assertEquals(before,portfolio.snapshot());
        portfolio.setFeed(false,null);portfolio.tick();
        assertEquals(LimitOrder.Status.OPEN,portfolio.limitOrder("limit-buy").status());
        portfolio.setFeed(true,null);portfolio.tick();
        var filled=portfolio.limitOrder("limit-buy");
        assertEquals(LimitOrder.Status.FILLED,filled.status());assertEquals(before.seq()+1,filled.fillSeq().longValue());
        portfolio.tick();assertEquals(before.seq()+1,portfolio.snapshot().seq());
        mvc.perform(post("/api/limit-orders").contentType("application/json").content(body))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FILLED"));
        mvc.perform(get("/api/limit-orders?status=FILLED")).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].id").value("limit-buy"));
        assertTrue(portfolio.reconcile().reconciled());
    }
    @Test void cancellationAndRejectedOrdersNeverCreateFills() throws Exception {
        portfolio.reset();long seq=portfolio.snapshot().seq();
        portfolio.placeLimit(new LimitOrder.Request("never","AAPL",buy,1,1));
        portfolio.tick();assertEquals(LimitOrder.Status.OPEN,portfolio.limitOrder("never").status());
        mvc.perform(post("/api/limit-orders/never/cancel")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(post("/api/limit-orders/never/cancel")).andExpect(status().isOk());
        portfolio.placeLimit(new LimitOrder.Request("oversell","AAPL",sell,100000,1));
        portfolio.tick();assertEquals(LimitOrder.Status.REJECTED,portfolio.limitOrder("oversell").status());
        assertEquals(seq,portfolio.snapshot().seq());assertTrue(portfolio.reconcile().reconciled());
        portfolio.reset();assertTrue(portfolio.limitPage(null,50,null).items().isEmpty());
    }
}
