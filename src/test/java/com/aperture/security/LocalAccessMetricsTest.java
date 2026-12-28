package com.aperture.security;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import static org.junit.jupiter.api.Assertions.*;

class LocalAccessMetricsTest {
    @Test void metricsHaveFixedOutcomeTagsAndNoUserIdentity(){
        var registry=new SimpleMeterRegistry();
        var metrics=new LocalAccessMetrics(registry,new LocalAccessSettings(true,"owner","test-owner-only-credential","observer","test-observer-only-credential"));
        var attempt=UsernamePasswordAuthenticationToken.unauthenticated("fictional-user","not-a-real-password");
        metrics.success(new AuthenticationSuccessEvent(attempt));
        metrics.failure(new AuthenticationFailureBadCredentialsEvent(attempt,new BadCredentialsException("example")));
        assertEquals(1,registry.get("aperture.local.authentication.attempts").tag("outcome","success").counter().count());
        assertEquals(1,registry.get("aperture.local.authentication.attempts").tag("outcome","failure").counter().count());
        assertTrue(registry.getMeters().stream().noneMatch(m->m.getId().toString().contains("fictional-user")));
    }
}
