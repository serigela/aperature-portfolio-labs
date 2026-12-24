package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:projection;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
@AutoConfigureMockMvc
class RiskProjectionApiTest {
    @Autowired MockMvc mvc;
    @Autowired PortfolioService portfolio;

    @Test void validatesHistoryAndSettingsThenReturnsReproducibleReadOnlyProjection() throws Exception {
        mvc.perform(get("/api/risk/projection")).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Bootstrap requires 20–300 observed tick returns"));
        mvc.perform(get("/api/risk/projection?paths=10001")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/risk/projection?horizonTicks=0")).andExpect(status().isBadRequest());
        for (int i=0; i<20; i++) portfolio.tick();
        var before = portfolio.snapshot(false);
        String url="/api/risk/projection?horizonTicks=5&paths=500&seed=123";
        String first=mvc.perform(get(url)).andExpect(status().isOk())
            .andExpect(jsonPath("$.asOfTick").value(20))
            .andExpect(jsonPath("$.equityCents").isNumber())
            .andExpect(jsonPath("$.distribution.paths").value(500))
            .andExpect(jsonPath("$.distribution.horizonTicks").value(5))
            .andExpect(jsonPath("$.distribution.observations").value(20))
            .andExpect(jsonPath("$.distribution.expectedShortfall95").isNumber())
            .andReturn().getResponse().getContentAsString();
        String second=mvc.perform(get(url)).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        assertEquals(first, second);
        assertEquals(before, portfolio.snapshot(false));
    }
}
