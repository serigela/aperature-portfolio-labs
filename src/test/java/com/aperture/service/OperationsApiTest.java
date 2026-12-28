package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:operations;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "aperture.feed-enabled=false","aperture.reconciliation-enabled=false"
})
@AutoConfigureMockMvc
class OperationsApiTest {
    @Autowired MockMvc mvc;
    @Test void disabledCheckIsExplicitAndNotCacheable() throws Exception{
        mvc.perform(get("/api/operations/reconciliation")).andExpect(status().isOk())
            .andExpect(header().string("Cache-Control","no-store"))
            .andExpect(jsonPath("$.observation.status").value("DISABLED"))
            .andExpect(jsonPath("$.stale").value(false))
            .andExpect(jsonPath("$.observedAtMs").isNumber());
    }
}
