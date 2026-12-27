package com.aperture.domain;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AllocationTargetsTest {
    @Test void cashIsResidualAndInputIsCopied(){
        var map=new HashMap<>(Map.of("AAPL",2500,"SPY",5000));
        var targets=new AllocationTargets(map);map.clear();
        assertEquals(2500,targets.cashBps());assertEquals(0,targets.bps("MSFT"));
        assertEquals(2500,targets.bps("AAPL"));
        assertThrows(UnsupportedOperationException.class,()->targets.weights().clear());
    }
    @Test void invalidTargetsAreRejected(){
        assertThrows(IllegalArgumentException.class,()->new AllocationTargets(null));
        assertThrows(IllegalArgumentException.class,()->new AllocationTargets(Map.of("AAPL",5001,"SPY",5000)));
        assertThrows(IllegalArgumentException.class,()->new AllocationTargets(Map.of("INVALID",0)));
        assertThrows(IllegalArgumentException.class,()->new AllocationTargets(Map.of("AAPL",-1)));
        var map=new HashMap<String,Integer>();map.put("AAPL",null);
        assertThrows(IllegalArgumentException.class,()->new AllocationTargets(map));
        assertEquals(10000,new AllocationTargets(Map.of()).cashBps());
    }
}
