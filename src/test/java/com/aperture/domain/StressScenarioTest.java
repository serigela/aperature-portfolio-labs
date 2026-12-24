package com.aperture.domain;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class StressScenarioTest {
    @Test void sectorOverridesAndCashAreReconciled(){
        var r=StressScenario.calculate(10000,Map.of("Technology",20000L,"Financials",10000L),-1000,Map.of("Financials",500));
        assertEquals(40000,r.equityBefore());
        assertEquals(38500,r.equityAfter());
        assertEquals(-1500,r.pnl());
        assertEquals(-2000L,r.sectorPnl().get("Technology"));
        assertEquals(500L,r.sectorPnl().get("Financials"));
    }
    @Test void totalLossCannotReduceCash(){
        assertEquals(500,StressScenario.calculate(500,Map.of("Technology",1000L),-10000,Map.of()).equityAfter());
    }
    @Test void rejectsUnknownSectorAndOutOfRangeShock(){
        assertThrows(IllegalArgumentException.class,()->StressScenario.calculate(10,Map.of("Technology",100L),-10001,Map.of()));
        assertThrows(IllegalArgumentException.class,()->StressScenario.calculate(10,Map.of("Technology",100L),0,Map.of("Other",100)));
    }
}
