package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:api;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
@AutoConfigureMockMvc
class ApiContractTest {
    @Autowired MockMvc mvc;
    @Test void contract() throws Exception{
        mvc.perform(get("/api/portfolio")).andExpect(status().isOk()).andExpect(jsonPath("$.positions.AAPL.qty").value(60));
        mvc.perform(post("/api/orders").contentType("application/json").content("{\"id\":\"api-order\",\"symbol\":\"AAPL\",\"side\":\"buy\",\"qty\":1}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FILLED"));
        mvc.perform(post("/api/orders").contentType("application/json").content("{\"id\":\"invalid-order\",\"symbol\":\"AAPL\",\"side\":\"sell\",\"qty\":9999}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").exists());
        mvc.perform(get("/api/audit")).andExpect(status().isOk()).andExpect(jsonPath("$.reconciled").value(true));
        mvc.perform(get("/api/risk")).andExpect(status().isOk()).andExpect(jsonPath("$.equity").exists());
        mvc.perform(post("/api/reset")).andExpect(status().isBadRequest());
    }
}
