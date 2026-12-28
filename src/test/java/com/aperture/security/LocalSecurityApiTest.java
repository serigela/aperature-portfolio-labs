package com.aperture.security;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:local_access;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false","aperture.reconciliation-enabled=false","aperture.auth-enabled=true",
 "aperture.owner-password=test-owner-only-credential","aperture.observer-password=test-observer-only-credential"
})
@AutoConfigureMockMvc
class LocalSecurityApiTest {
    @Autowired MockMvc mvc;
    static String basic(String user,String password){
        return "Basic "+Base64.getEncoder().encodeToString((user+":"+password).getBytes(StandardCharsets.UTF_8));
    }
    static final String OWNER=basic("owner","test-owner-only-credential");
    static final String OBSERVER=basic("observer","test-observer-only-credential");

    @Test void protectsTheTerminalAndReadEndpoints() throws Exception{
        mvc.perform(get("/")).andExpect(status().isUnauthorized()).andExpect(header().exists("WWW-Authenticate"));
        mvc.perform(get("/api/portfolio").header("Authorization",basic("owner","wrong-test-password")))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/portfolio").header("Authorization",OBSERVER)).andExpect(status().isOk());
        mvc.perform(get("/api/portfolio").header("Authorization",OWNER)).andExpect(status().isOk());
        mvc.perform(get("/actuator/health").header("Authorization",OBSERVER)).andExpect(status().isForbidden());
        mvc.perform(get("/actuator/health").header("Authorization",OWNER)).andExpect(status().isOk());
    }
    @Test void sessionExposesRoleAndCsrfButNeverCredentialMaterial() throws Exception{
        mvc.perform(get("/api/session").header("Authorization",OBSERVER))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
            .andExpect(jsonPath("$.mode").value("LOCAL_AUTH"))
            .andExpect(jsonPath("$.username").value("observer"))
            .andExpect(jsonPath("$.role").value("OBSERVER"))
            .andExpect(jsonPath("$.canMutate").value(false))
            .andExpect(jsonPath("$.canInspectActuator").value(false))
            .andExpect(jsonPath("$.csrfHeader").value("X-CSRF-TOKEN"))
            .andExpect(jsonPath("$.csrfToken").isNotEmpty());
        mvc.perform(get("/api/session").header("Authorization",OWNER))
            .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("OWNER"))
            .andExpect(jsonPath("$.canMutate").value(true))
            .andExpect(jsonPath("$.canInspectActuator").value(true))
            .andExpect(jsonPath("$.password").doesNotExist());
    }
    @Test void evenOwnerCannotSubmitWithoutCsrfToken() throws Exception{
        mvc.perform(post("/api/reset").header("Authorization",OWNER).header("X-Confirm-Reset","RESET-DEMO"))
            .andExpect(status().isForbidden());
    }
}
