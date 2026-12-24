package com.aperture.service;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:compact;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","aperture.feed-enabled=false"})
@AutoConfigureMockMvc
class CompactSnapshotTest {
    @Autowired PortfolioService service;
    @Autowired MockMvc mvc;
    @Test void optOutPreservesPortfolioAndLegacyContract() throws Exception {
        var full=service.snapshot();
        var compact=service.snapshot(false);
        assertFalse(full.transactions().isEmpty());
        assertTrue(compact.transactions().isEmpty());
        assertEquals(full.cash(),compact.cash());
        assertEquals(full.positions(),compact.positions());
        assertEquals(full.history(),compact.history());
        assertEquals(full.seq(),compact.seq());
        mvc.perform(get("/api/portfolio").param("includeTransactions","false"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.transactions").isEmpty());
        mvc.perform(get("/api/portfolio")).andExpect(status().isOk()).andExpect(jsonPath("$.transactions[0]").exists());
    }
}
