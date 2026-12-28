package com.aperture.service;

import com.aperture.domain.ReconciliationCheck;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.transaction.event.TransactionalEventListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** In-memory, read-only operational observation. The database remains authoritative. */
@Service
public class ReconciliationMonitor {
    private static final Logger LOG=LoggerFactory.getLogger(ReconciliationMonitor.class);
    public enum Status { NOT_RUN, PASS, MISMATCH, CAPACITY, ERROR, DISABLED }
    public record Observation(Status status,Long completedAtMs,ReconciliationCheck check) {}
    public record View(Observation observation,long observedAtMs,long staleAfterMs,boolean stale) {}
    private final PortfolioService portfolio;
    private final boolean enabled;
    private final long intervalMs;
    private final MeterRegistry meters;
    private final AtomicReference<Observation> latest;

    public ReconciliationMonitor(PortfolioService portfolio,MeterRegistry meters,
        @Value("${aperture.reconciliation-enabled:true}") boolean enabled,
        @Value("${aperture.reconciliation-ms:60000}") long intervalMs) {
        if(intervalMs<10000||intervalMs>3600000)
            throw new IllegalArgumentException("Reconciliation interval must be 10000–3600000 milliseconds");
        this.portfolio=portfolio;
        this.meters=meters;
        this.enabled=enabled;
        this.intervalMs=intervalMs;
        this.latest=new AtomicReference<>(new Observation(enabled?Status.NOT_RUN:Status.DISABLED,null,null));
    }

    @Scheduled(fixedDelayString="${aperture.reconciliation-ms:60000}",initialDelayString="${aperture.reconciliation-ms:60000}")
    public synchronized void check(){
        if(!enabled)return;
        long started=System.nanoTime();
        Observation previous=latest.get();
        Observation completed;
        try {
            var sample=portfolio.reconciliationCheck();
            var status=Status.valueOf(sample.outcome().name());
            completed=new Observation(status,System.currentTimeMillis(),sample);
            if(status!=Status.PASS)
                LOG.warn("Simulated reconciliation outcome={} tick={} seq={}",status,sample.asOfTick(),sample.asOfSeq());
        }catch(RuntimeException failure){
            completed=new Observation(Status.ERROR,System.currentTimeMillis(),null);
            // No SQL, account balances, request IDs, or exception message in routine logs.
            LOG.warn("Simulated reconciliation failed: {}",failure.getClass().getSimpleName());
        }
        // A committed reset changes the cached generation; discard any pre-reset observation.
        latest.compareAndSet(previous,completed);
        meters.timer("aperture.reconciliation.duration","outcome",completed.status().name())
            .record(System.nanoTime()-started,TimeUnit.NANOSECONDS);
    }

    @TransactionalEventListener
    public void resetCommitted(PortfolioService.DemoReset ignored){
        latest.set(new Observation(enabled?Status.NOT_RUN:Status.DISABLED,null,null));
    }

    public View view(){
        var observation=latest.get();
        long now=System.currentTimeMillis(),staleAfter=intervalMs*2;
        boolean stale=observation.completedAtMs()!=null&&now-observation.completedAtMs()>staleAfter;
        return new View(observation,now,staleAfter,stale);
    }
}
