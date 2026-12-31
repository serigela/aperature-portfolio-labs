package com.aperture.service;

import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Optional local consumer. One bounded transaction per scheduled invocation. */
@Service
public class EventProjectionWorker {
    private static final Logger LOG=LoggerFactory.getLogger(EventProjectionWorker.class);
    public enum Outcome { DISABLED, NOT_RUN, IDLE, PROCESSED, ERROR }
    public record Observation(Outcome outcome,Long completedAtMs,Integer processedInBatch,Boolean hasMore){}
    public record View(boolean enabled,long intervalMs,int batchSize,Observation observation){}
    private final EventProjectionService consumer;
    private final MeterRegistry meters;
    private final boolean enabled;
    private final long intervalMs;
    private final int batchSize;
    private final AtomicReference<Observation> latest;

    public EventProjectionWorker(EventProjectionService consumer,MeterRegistry meters,
        @Value("${aperture.projection-worker-enabled:false}") boolean enabled,
        @Value("${aperture.projection-worker-ms:10000}") long intervalMs,
        @Value("${aperture.projection-worker-batch:100}") int batchSize){
        if(intervalMs<1000||intervalMs>3600000)
            throw new IllegalArgumentException("Projection worker interval must be 1000–3600000 milliseconds");
        EventJournal.validateLimit(batchSize);
        this.consumer=consumer;this.meters=meters;this.enabled=enabled;
        this.intervalMs=intervalMs;this.batchSize=batchSize;
        latest=new AtomicReference<>(new Observation(enabled?Outcome.NOT_RUN:Outcome.DISABLED,null,null,null));
    }

    @Scheduled(fixedDelayString="${aperture.projection-worker-ms:10000}",
        initialDelayString="${aperture.projection-worker-ms:10000}")
    public synchronized void process(){
        if(!enabled)return;
        long started=System.nanoTime();
        Observation completed;
        try{
            var batch=consumer.advance(batchSize);
            completed=new Observation(batch.processedInBatch()==0?Outcome.IDLE:Outcome.PROCESSED,
                System.currentTimeMillis(),batch.processedInBatch(),batch.hasMore());
            meters.counter("aperture.projection.worker.events").increment(batch.processedInBatch());
        }catch(RuntimeException failure){
            // The transactional consumer rolled back; leave the checkpoint alone and wait for the next scheduled run.
            completed=new Observation(Outcome.ERROR,System.currentTimeMillis(),null,null);
            LOG.warn("Local projection worker failed: {}",failure.getClass().getSimpleName());
        }
        latest.set(completed);
        meters.timer("aperture.projection.worker.duration","outcome",completed.outcome().name())
            .record(System.nanoTime()-started,TimeUnit.NANOSECONDS);
    }
    public View view(){return new View(enabled,intervalMs,batchSize,latest.get());}
}
