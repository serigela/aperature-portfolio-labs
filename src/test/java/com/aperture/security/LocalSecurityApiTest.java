package com.aperture.security;

import java.nio.charset.StandardCharsets;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.aperture.service.PortfolioService;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.junit.jupiter.api.Assertions.*;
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
    @Autowired ObjectMapper json;
    @Autowired PortfolioService portfolio;
    static String basic(String user,String password){
        return "Basic "+Base64.getEncoder().encodeToString((user+":"+password).getBytes(StandardCharsets.UTF_8));
    }
    static final String OWNER=basic("owner","test-owner-only-credential");
    static final String OBSERVER=basic("observer","test-observer-only-credential");

    @Test void protectsTheTerminalAndReadEndpoints() throws Exception{
        mvc.perform(get("/")).andExpect(status().isUnauthorized()).andExpect(header().exists("WWW-Authenticate"));
        mvc.perform(get("/api/session")).andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("Local authentication required"))
            .andExpect(header().exists("X-Request-Id")).andExpect(header().string("Cache-Control","no-store"));
        mvc.perform(get("/api/portfolio").header("Authorization",basic("owner","wrong-test-password")))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/portfolio").header("Authorization",OBSERVER)).andExpect(status().isOk());
        mvc.perform(get("/api/portfolio").header("Authorization",OWNER)).andExpect(status().isOk());
        mvc.perform(get("/actuator/health").header("Authorization",OBSERVER)).andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("Access denied or session verification expired"))
            .andExpect(header().exists("X-Request-Id"));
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
    private record Token(MockHttpSession session,String header,String value) {}
    private Token token(String authorization)throws Exception{
        var result=mvc.perform(get("/api/session").header("Authorization",authorization))
            .andExpect(status().isOk()).andReturn();
        var body=json.readTree(result.getResponse().getContentAsString());
        return new Token((MockHttpSession)result.getRequest().getSession(false),
            body.get("csrfHeader").asText(),body.get("csrfToken").asText());
    }
    private MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request,String authorization,Token token){
        return request.session(token.session()).header("Authorization",authorization).header(token.header(),token.value());
    }
    @Test void observerCannotMutateEvenWithValidTokenButCanCalculateReadOnlyPreviews() throws Exception{
        var before=portfolio.snapshot();
        var token=token(OBSERVER);
        mvc.perform(authorized(post("/api/orders"),OBSERVER,token).contentType("application/json")
            .content("{\"id\":\"observer-denied\",\"symbol\":\"AAPL\",\"side\":\"buy\",\"qty\":1}"))
            .andExpect(status().isForbidden());
        mvc.perform(authorized(post("/api/limit-orders"),OBSERVER,token).contentType("application/json")
            .content("{\"id\":\"observer-limit\",\"symbol\":\"AAPL\",\"side\":\"buy\",\"quantity\":1,\"limitPrice\":1}"))
            .andExpect(status().isForbidden());
        mvc.perform(authorized(post("/api/limit-orders/not-real/cancel"),OBSERVER,token)).andExpect(status().isForbidden());
        mvc.perform(authorized(put("/api/feed"),OBSERVER,token).contentType("application/json")
            .content("{\"running\":false}")).andExpect(status().isForbidden());
        mvc.perform(authorized(post("/api/reset"),OBSERVER,token).header("X-Confirm-Reset","RESET-DEMO")).andExpect(status().isForbidden());
        mvc.perform(authorized(post("/api/rebalance/preview"),OBSERVER,token).contentType("application/json")
            .content("{\"weights\":{}}")).andExpect(status().isOk());
        mvc.perform(authorized(post("/api/risk/stress"),OBSERVER,token).contentType("application/json")
            .content("{\"defaultBps\":-100,\"sectorShocks\":{}}")).andExpect(status().isOk());
        assertEquals(before,portfolio.snapshot());
    }
    @Test void ownerCanTradeWithTokenButCannotUseTokenFromAnotherSession() throws Exception{
        var token=token(OWNER);
        var unrelated=token(OWNER);
        var before=portfolio.snapshot();
        String order="{\"id\":\"owner-allowed\",\"symbol\":\"AAPL\",\"side\":\"buy\",\"qty\":1}";
        mvc.perform(post("/api/orders").session(unrelated.session()).header("Authorization",OWNER)
            .header(token.header(),token.value()).contentType("application/json").content(order))
            .andExpect(status().isForbidden());
        assertEquals(before,portfolio.snapshot());
        mvc.perform(authorized(post("/api/orders"),OWNER,token).contentType("application/json").content(order))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FILLED"));
        assertEquals(before.seq()+1,portfolio.snapshot().seq());
    }
    @Test void credentialsAreCheckedPerRequestAndSessionCookieAloneCannotGrantAccess() throws Exception{
        var token=token(OWNER);
        mvc.perform(get("/api/portfolio").session(token.session())).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/metrics").session(token.session()).header("Authorization",OBSERVER))
            .andExpect(status().isForbidden());
        mvc.perform(authorized(post("/api/unregistered-command"),OWNER,token)).andExpect(status().isForbidden());
    }
    @Test void projectionReadsAreSharedButAdvanceRequiresOwnerAndCsrf() throws Exception{
        mvc.perform(get("/api/events/projection")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/events/projection").header("Authorization",OBSERVER))
            .andExpect(status().isOk()).andExpect(jsonPath("$.pendingCount").isNumber());
        mvc.perform(get("/api/events/projection/audit").header("Authorization",OBSERVER))
            .andExpect(status().isOk()).andExpect(jsonPath("$.reconciled").isBoolean());
        mvc.perform(get("/api/events/projection/worker")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/events/projection/worker").header("Authorization",OBSERVER))
            .andExpect(status().isOk()).andExpect(jsonPath("$.observation.outcome").value("DISABLED"));
        mvc.perform(get("/api/events/projection/inspection").header("Authorization",OBSERVER))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
            .andExpect(jsonPath("$.audit.reconciled").isBoolean())
            .andExpect(jsonPath("$.worker.enabled").value(false));
        var observer=token(OBSERVER);var owner=token(OWNER);
        mvc.perform(authorized(post("/api/events/projection/advance"),OBSERVER,observer)).andExpect(status().isForbidden());
        mvc.perform(post("/api/events/projection/advance").header("Authorization",OWNER)).andExpect(status().isForbidden());
        mvc.perform(authorized(post("/api/events/projection/advance").param("limit","201"),OWNER,owner)).andExpect(status().isBadRequest());
        mvc.perform(authorized(post("/api/events/projection/advance"),OWNER,owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.processedInBatch").isNumber());
    }
    @Test void eventJournalIsReadOnlyAndUsesExistingRoleBoundary() throws Exception{
        mvc.perform(get("/api/events")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/events/recent").header("Authorization",OBSERVER))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
            .andExpect(jsonPath("$.items").isArray());
        mvc.perform(get("/api/events").header("Authorization",OWNER).param("limit","201"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").isNotEmpty());
        mvc.perform(get("/api/events").header("Authorization",OWNER).param("afterId","4").param("throughId","3"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/events").header("Authorization",OWNER).param("type","UNKNOWN"))
            .andExpect(status().isBadRequest());
        var token=token(OWNER);
        mvc.perform(authorized(post("/api/events"),OWNER,token)).andExpect(status().isForbidden());
    }
    @Test void observerCanReadExportAndStreamButAnonymousCannot() throws Exception{
        mvc.perform(get("/api/executions/export")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/stream")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/executions/export").header("Authorization",OBSERVER))
            .andExpect(status().isOk()).andExpect(header().exists("Content-Disposition"))
            .andExpect(content().contentTypeCompatibleWith("text/csv"));
        var stream=mvc.perform(get("/api/stream").header("Authorization",OBSERVER))
            .andExpect(status().isOk()).andExpect(request().asyncStarted()).andReturn();
        stream.getRequest().getAsyncContext().complete();
    }
    @Test void evenOwnerCannotSubmitWithoutCsrfToken() throws Exception{
        mvc.perform(post("/api/reset").header("Authorization",OWNER).header("X-Confirm-Reset","RESET-DEMO"))
            .andExpect(status().isForbidden());
    }
}
