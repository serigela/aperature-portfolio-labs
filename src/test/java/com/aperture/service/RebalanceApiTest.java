package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:rebalance;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
@AutoConfigureMockMvc
class RebalanceApiTest {
    @Autowired PortfolioService portfolio;
    @Autowired MockMvc mvc;
    @Test void previewDoesNotTradeOrChangeLedger() throws Exception {
        portfolio.reset();var before=portfolio.snapshot();
        mvc.perform(post("/api/rebalance/preview").contentType("application/json").content("{\"weights\":{\"SPY\":5000,\"TLT\":2500}}"))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
            .andExpect(jsonPath("$.cashTargetBps").value(2500))
            .andExpect(jsonPath("$.seq").value((int)before.seq()))
            .andExpect(jsonPath("$.rows.length()").value(8));
        assertEquals(before,portfolio.snapshot());assertTrue(portfolio.reconcile().reconciled());
    }
    @Test void rejectsInvalidOrFractionalTargets() throws Exception {
        for(String body:new String[]{"{\"weights\":{\"AAPL\":10001}}","{\"weights\":{\"ABC\":100}}","{\"weights\":null}","{\"weights\":{\"AAPL\":1.5}}"}){
            mvc.perform(post("/api/rebalance/preview").contentType("application/json").content(body)).andExpect(status().isBadRequest());
        }
    }
}
