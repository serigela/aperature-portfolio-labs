package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:benchmark;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
@AutoConfigureMockMvc
class BenchmarkApiTest {
    @Autowired PortfolioService portfolio;
    @Autowired BenchmarkService benchmark;
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;
    @Test void storesActualSyntheticQuoteReturnAndClearsOnReset() throws Exception {
        portfolio.reset();
        mvc.perform(get("/api/benchmark")).andExpect(status().isOk())
            .andExpect(jsonPath("$.metrics.observations").value(0)).andExpect(jsonPath("$.points").isEmpty());
        var before=portfolio.snapshot(false);
        portfolio.tick();
        var after=portfolio.snapshot(false);
        var pair=portfolio.benchmarkSample().pairs().getFirst();
        long old=before.quotes().get("SPY"),price=after.quotes().get("SPY");
        assertEquals((price-old)/(double)old,pair.benchmarkReturn(),1e-12);
        assertEquals(after.returns().getFirst(),pair.portfolioReturn(),1e-12);
        assertEquals(after.seq(),benchmark.report().asOfSeq());
        mvc.perform(get("/api/benchmark")).andExpect(status().isOk())
            .andExpect(jsonPath("$.metrics.observations").value(1))
            .andExpect(jsonPath("$.points[0].portfolioIndex").value(100.0));
        assertEquals(after,portfolio.snapshot(false));
        portfolio.reset();assertTrue(benchmark.report().points().isEmpty());
    }
    @Test void retentionAndPreMigrationHistoryAreNotBackfilled(){
        portfolio.reset();
        for(int i=0;i<305;i++)portfolio.tick();
        var full=benchmark.report();
        assertEquals(300,full.metrics().observations());assertEquals(6L,full.metrics().fromTick().longValue());
        assertEquals(301,full.points().size());
        // Simulate account observations written before V3 existed; keep actual portfolio history.
        db.update("DELETE FROM benchmark_tick WHERE tick<10");
        var suffix=benchmark.report();
        assertEquals(296,suffix.metrics().observations());
        assertEquals(10L,suffix.metrics().fromTick().longValue());
        assertEquals(9,suffix.points().getFirst().tick());
    }
}
