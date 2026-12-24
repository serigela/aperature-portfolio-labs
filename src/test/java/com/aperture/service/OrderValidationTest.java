package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:validation;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
@AutoConfigureMockMvc
class OrderValidationTest {
    @Autowired MockMvc mvc;
    @Autowired PortfolioService service;
    @Test void rejectsFractionalNullAndMalformedOrdersWithoutMutation() throws Exception {
        var before=service.snapshot();
        for(String qty:new String[]{"1.9","null","0","-1"}) {
            String body="{\"id\":\"invalid-qty\",\"symbol\":\"AAPL\",\"side\":\"buy\",\"qty\":"+qty+"}";
            mvc.perform(post("/api/orders").contentType("application/json").content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").exists());
        }
        mvc.perform(post("/api/orders").contentType("application/json").content("{"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").exists());
        assertEquals(before, service.snapshot());
    }
}
