package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:executionlookup;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "aperture.feed-enabled=false","aperture.reconciliation-enabled=false"
})
@AutoConfigureMockMvc
class ExecutionLookupApiTest {
    @Autowired MockMvc mvc;
    @Autowired PortfolioService portfolio;
    @Test void returnsOriginalFillWithoutSubmittingAnOrder() throws Exception{
        var fill=portfolio.execute(new PortfolioService.Order("lookup-001","AAPL",
            com.aperture.domain.PortfolioMath.Side.buy,1,null));
        var before=portfolio.snapshot();
        mvc.perform(get("/api/orders/execution").param("requestId","lookup-001"))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
            .andExpect(jsonPath("$.id").value(fill.id())).andExpect(jsonPath("$.seq").value((int)fill.seq()))
            .andExpect(jsonPath("$.price").value((int)fill.price()));
        mvc.perform(get("/api/orders/execution").param("requestId","unseen"))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").exists());
        mvc.perform(get("/api/orders/execution").param("requestId","invalid id"))
            .andExpect(status().isBadRequest());
        assertEquals(before,portfolio.snapshot());
        portfolio.reset();
        mvc.perform(get("/api/orders/execution").param("requestId","lookup-001"))
            .andExpect(status().isNotFound());
    }
}
