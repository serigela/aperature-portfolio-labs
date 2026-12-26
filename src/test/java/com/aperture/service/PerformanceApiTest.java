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
 "spring.datasource.url=jdbc:h2:mem:performance;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
@AutoConfigureMockMvc
class PerformanceApiTest {
    @Autowired PortfolioService portfolio;
    @Autowired PerformanceService performance;
    @Autowired MockMvc mvc;
    @Test void reportUsesConsistentReadOnlySnapshotAndCompleteWindows() throws Exception {
        portfolio.reset();
        mvc.perform(get("/api/performance")).andExpect(status().isOk())
            .andExpect(jsonPath("$.returns.observations").value(0))
            .andExpect(jsonPath("$.windows[0].available").value(0));
        for(int i=0;i<10;i++)portfolio.tick();
        var before=portfolio.snapshot();
        var r=performance.report();
        assertEquals(before.tick(),r.asOfTick());
        assertEquals(portfolio.risk().equity(),r.equityCents());
        assertNotNull(r.windows().getFirst().cumulativeReturn());
        assertNull(r.windows().get(1).cumulativeReturn());
        assertEquals(before,portfolio.snapshot());
        mvc.perform(get("/api/performance")).andExpect(status().isOk())
            .andExpect(jsonPath("$.returns.observations").value(10))
            .andExpect(jsonPath("$.windows[0].cumulativeReturn").isNumber())
            .andExpect(jsonPath("$.instrumentConcentration.hhi").isNumber());
    }
}
