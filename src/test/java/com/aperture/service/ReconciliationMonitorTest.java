package com.aperture.service;

import com.aperture.domain.ReconciliationCheck;
import org.junit.jupiter.api.Test;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReconciliationMonitorTest {
    @Test void cacheDistinguishesNotRunPassMismatchAndFailure(){
        var portfolio=mock(PortfolioService.class);
        var meters=new SimpleMeterRegistry();
        var monitor=new ReconciliationMonitor(portfolio,meters,true,60000);
        assertEquals(ReconciliationMonitor.Status.NOT_RUN,monitor.view().observation().status());
        when(portfolio.reconciliationCheck()).thenReturn(
            ReconciliationCheck.examined(1,6,6,0,true,true),
            ReconciliationCheck.examined(2,7,7,0,false,true)).thenThrow(new IllegalStateException("private SQL detail"));
        monitor.check();
        var pass=monitor.view();
        assertEquals(ReconciliationMonitor.Status.PASS,pass.observation().status());
        assertFalse(pass.stale());
        monitor.view();
        verify(portfolio,times(1)).reconciliationCheck();
        monitor.check();
        assertEquals(ReconciliationMonitor.Status.MISMATCH,monitor.view().observation().status());
        monitor.check();
        var failed=monitor.view().observation();
        assertEquals(ReconciliationMonitor.Status.ERROR,failed.status());
        assertNull(failed.check());
        assertNotNull(failed.completedAtMs());
        assertEquals(1,meters.get("aperture.reconciliation.duration").tag("outcome","PASS").timer().count());
        assertEquals(1,meters.get("aperture.reconciliation.duration").tag("outcome","MISMATCH").timer().count());
        assertEquals(1,meters.get("aperture.reconciliation.duration").tag("outcome","ERROR").timer().count());
    }

    @Test void committedResetInvalidatesEvenAnInFlightPreResetSample(){
        var portfolio=mock(PortfolioService.class);
        var monitor=new ReconciliationMonitor(portfolio,new SimpleMeterRegistry(),true,60000);
        when(portfolio.reconciliationCheck()).thenAnswer(invocation->{
            monitor.resetCommitted(new PortfolioService.DemoReset());
            return ReconciliationCheck.examined(42,10,10,0,true,true);
        });
        monitor.check();
        assertEquals(ReconciliationMonitor.Status.NOT_RUN,monitor.view().observation().status());
        assertNull(monitor.view().observation().check());
    }

    @Test void disabledMonitorNeverReadsDatabase(){
        var portfolio=mock(PortfolioService.class);
        var meters=new SimpleMeterRegistry();
        var monitor=new ReconciliationMonitor(portfolio,meters,false,60000);
        monitor.check();
        assertEquals(ReconciliationMonitor.Status.DISABLED,monitor.view().observation().status());
        verifyNoInteractions(portfolio);
        assertTrue(meters.getMeters().isEmpty());
        assertThrows(IllegalArgumentException.class,()->new ReconciliationMonitor(portfolio,meters,true,1));
    }
}
