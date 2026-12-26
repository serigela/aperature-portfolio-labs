package com.aperture.service;

import jakarta.annotation.PreDestroy;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.io.IOException;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Bounded latest-state fanout. One consistent compact snapshot per cycle, not per client.
 * Slow clients never hold the database lock or block the market scheduler.
 */
@Service
public class SnapshotStream {
    static final int MAX_CLIENTS=32;
    private final PortfolioService portfolio;
    private final ConcurrentMap<SseEmitter,AtomicBoolean> clients=new ConcurrentHashMap<>();
    private final ThreadPoolExecutor senders=new ThreadPoolExecutor(4,4,0,TimeUnit.MILLISECONDS,
        new ArrayBlockingQueue<>(MAX_CLIENTS),r->{
            Thread t=new Thread(r,"aperture-sse");t.setDaemon(true);return t;
        });
    public SnapshotStream(PortfolioService portfolio){this.portfolio=portfolio;}

    public synchronized SseEmitter subscribe(){
        if(clients.size()>=MAX_CLIENTS)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Snapshot stream capacity reached");
        SseEmitter emitter=new SseEmitter(120_000L);
        clients.put(emitter,new AtomicBoolean());
        emitter.onCompletion(()->clients.remove(emitter));
        emitter.onTimeout(()->{clients.remove(emitter);emitter.complete();});
        emitter.onError(error->clients.remove(emitter));
        return emitter;
    }
    @Scheduled(fixedDelayString="${aperture.stream-ms:2500}")
    public void publish(){
        if(clients.isEmpty())return;
        var snapshot=portfolio.snapshot(false);
        clients.forEach((emitter,pending)->{
            if(!pending.compareAndSet(false,true))return;
            try {
                senders.execute(()->{
                    try{
                        if(clients.containsKey(emitter))
                            emitter.send(SseEmitter.event().name("snapshot").reconnectTime(2500)
                                .data(snapshot,MediaType.APPLICATION_JSON));
                    }catch(IOException|RuntimeException error){
                        clients.remove(emitter);
                        try{emitter.complete();}catch(RuntimeException ignored){}
                    }finally{pending.set(false);}
                });
            }catch(RejectedExecutionException saturated){pending.set(false);}
        });
    }
    @PreDestroy public void close(){
        senders.shutdownNow();
        clients.keySet().forEach(emitter->{try{emitter.complete();}catch(RuntimeException ignored){}});
        clients.clear();
    }
}
