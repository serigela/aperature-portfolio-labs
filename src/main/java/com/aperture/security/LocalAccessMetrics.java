package com.aperture.security;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

/** Process-local counts of authentication attempts, not unique sessions or financial events. */
@Component
public class LocalAccessMetrics {
    private final MeterRegistry meters;
    private final LocalAccessSettings settings;
    public LocalAccessMetrics(MeterRegistry meters,LocalAccessSettings settings){
        this.meters=meters;this.settings=settings;
    }
    @EventListener
    public void success(AuthenticationSuccessEvent ignored){count("success");}
    @EventListener
    public void failure(AbstractAuthenticationFailureEvent ignored){count("failure");}
    private void count(String outcome){
        if(settings.enabled())meters.counter("aperture.local.authentication.attempts","outcome",outcome).increment();
    }
}
