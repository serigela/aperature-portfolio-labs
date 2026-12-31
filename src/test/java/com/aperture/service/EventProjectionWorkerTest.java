package com.aperture.service;

import com.aperture.domain.EventProjection;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EventProjectionWorkerTest {
    private final EventProjectionService consumer=mock(EventProjectionService.class);
    private final SimpleMeterRegistry meters=new SimpleMeterRegistry();

    @Test void disabledWorkerDoesNotTouchConsumer(){
        var worker=new EventProjectionWorker(consumer,meters,false,1000,10);
        worker.process();
        verifyNoInteractions(consumer);
        assertEquals(EventProjectionWorker.Outcome.DISABLED,worker.view().observation().outcome());
    }
    @Test void processesOneBoundedBatchPerInvocationAndRecordsMetrics(){
        when(consumer.advance(10)).thenReturn(new EventProjectionService.Batch(10,EventProjection.empty(),true),
            new EventProjectionService.Batch(0,EventProjection.empty(),false));
        var worker=new EventProjectionWorker(consumer,meters,true,1000,10);
        assertEquals(EventProjectionWorker.Outcome.NOT_RUN,worker.view().observation().outcome());
        worker.process();
        assertEquals(EventProjectionWorker.Outcome.PROCESSED,worker.view().observation().outcome());
        assertTrue(worker.view().observation().hasMore());
        verify(consumer,times(1)).advance(10);
        worker.process();
        assertEquals(EventProjectionWorker.Outcome.IDLE,worker.view().observation().outcome());
        assertEquals(10.0,meters.get("aperture.projection.worker.events").counter().count());
    }
    @Test void failureWaitsForNextInvocationWithoutAnImmediateRetry(){
        when(consumer.advance(5)).thenThrow(new IllegalStateException("not exposed"))
            .thenReturn(new EventProjectionService.Batch(1,EventProjection.empty(),false));
        var worker=new EventProjectionWorker(consumer,meters,true,1000,5);
        worker.process();
        assertEquals(EventProjectionWorker.Outcome.ERROR,worker.view().observation().outcome());
        assertNull(worker.view().observation().processedInBatch());
        verify(consumer,times(1)).advance(5);
        worker.process();
        assertEquals(EventProjectionWorker.Outcome.PROCESSED,worker.view().observation().outcome());
        assertEquals(1,meters.get("aperture.projection.worker.duration").tag("outcome","ERROR").timer().count());
    }
    @Test void invalidConfigurationFailsFast(){
        assertThrows(IllegalArgumentException.class,()->new EventProjectionWorker(consumer,meters,true,999,10));
        assertThrows(IllegalArgumentException.class,()->new EventProjectionWorker(consumer,meters,true,1000,201));
    }
}
