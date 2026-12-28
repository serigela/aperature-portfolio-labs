package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:operations;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "aperture.feed-enabled=false","aperture.reconciliation-enabled=false"
})
@AutoConfigureMockMvc
class OperationsApiTest {
    @Autowired MockMvc mvc;
    @Test void safetyHeadersApplyToApiEvenWhenRejectingMutation() throws Exception{
        mvc.perform(post("/api/reset").header("Origin","https://example.invalid"))
            .andExpect(status().isForbidden())
            .andExpect(header().exists("X-Request-Id"))
            .andExpect(header().string("Cache-Control","no-store"))
            .andExpect(header().string("X-Frame-Options","DENY"))
            .andExpect(header().string("X-Content-Type-Options","nosniff"))
            .andExpect(header().string("Referrer-Policy","no-referrer"));
        mvc.perform(get("/api/portfolio?includeTransactions=false"))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
    }
    @Test void unauthenticatedDemoModeIsExplicit() throws Exception{
        mvc.perform(get("/api/session")).andExpect(status().isOk())
            .andExpect(jsonPath("$.mode").value("DEMO"))
            .andExpect(jsonPath("$.role").value("DEMO"))
            .andExpect(jsonPath("$.canMutate").value(true))
            .andExpect(jsonPath("$.csrfToken").doesNotExist());
    }
    @Test void disabledCheckIsExplicitAndNotCacheable() throws Exception{
        mvc.perform(get("/api/operations/reconciliation")).andExpect(status().isOk())
            .andExpect(header().string("Cache-Control","no-store"))
            .andExpect(jsonPath("$.observation.status").value("DISABLED"))
            .andExpect(jsonPath("$.stale").value(false))
            .andExpect(jsonPath("$.observedAtMs").isNumber());
    }
}
