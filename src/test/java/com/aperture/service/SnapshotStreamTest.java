package com.aperture.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;

class SnapshotStreamTest {
    @Test void noSubscribersMeansNoDatabaseWork(){
        var portfolio=mock(PortfolioService.class);
        var stream=new SnapshotStream(portfolio);
        try{stream.publish();verifyNoInteractions(portfolio);}finally{stream.close();}
    }
    @Test void sharedSnapshotAndBoundedClientCapacity(){
        var portfolio=mock(PortfolioService.class);
        var sample=new PortfolioService.State(100,0,0,0,true,1,
            Map.of(),Map.of(),Map.of(),List.of(),List.of(new PortfolioService.Snapshot(0,100)),List.of());
        when(portfolio.snapshot(false)).thenReturn(sample);
        var stream=new SnapshotStream(portfolio);
        try{
            for(int i=0;i<SnapshotStream.MAX_CLIENTS;i++)assertNotNull(stream.subscribe());
            var e=assertThrows(ResponseStatusException.class,stream::subscribe);
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE,e.getStatusCode());
            stream.publish();
            verify(portfolio,times(1)).snapshot(false);
            verifyNoMoreInteractions(portfolio);
        }finally{stream.close();}
    }
}
