package com.aperture.service;

import com.aperture.domain.ReconciliationCheck;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReconciliationMonitorTest {
    @Test void cacheDistinguishesNotRunPassMismatchAndFailure(){
        var portfolio=mock(PortfolioService.class);
        var monitor=new ReconciliationMonitor(portfolio,true,60000);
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
    }

    @Test void disabledMonitorNeverReadsDatabase(){
        var portfolio=mock(PortfolioService.class);
        var monitor=new ReconciliationMonitor(portfolio,false,60000);
        monitor.check();
        assertEquals(ReconciliationMonitor.Status.DISABLED,monitor.view().observation().status());
        verifyNoInteractions(portfolio);
        assertThrows(IllegalArgumentException.class,()->new ReconciliationMonitor(portfolio,true,1));
    }
}
