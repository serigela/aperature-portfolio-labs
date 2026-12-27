package com.aperture.domain;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class RebalancePlannerTest {
    private Map<String,Long> marks(long price){
        var result=new HashMap<String,Long>();for(var i:Instrument.UNIVERSE)result.put(i.symbol(),price);return result;
    }
    @Test void sellsFundBuysAndRoundingRemainsCash(){
        var plan=RebalancePlanner.plan(3,8,1000,Map.of("AAPL",new PortfolioMath.Position(9,2100)),marks(333),
            new AllocationTargets(Map.of("MSFT",5000,"AAPL",2500)));
        assertEquals(3997,plan.equity());
        assertEquals(1665,plan.buyNotional());assertEquals(2331,plan.sellNotional());
        assertEquals(1666,plan.projectedCash());assertEquals(plan.currentCash()+plan.sellNotional()-plan.buyNotional(),plan.projectedCash());
        assertEquals(plan.equity(),plan.projectedCash()+plan.rows().stream().mapToLong(RebalancePlanner.Row::projectedValue).sum());
        assertTrue(plan.driftAfterBps()<plan.driftBeforeBps());assertEquals(3,plan.tick());
    }
    @Test void allCashAndUnattainableShareTargets(){
        var cash=RebalancePlanner.plan(0,0,100,Map.of(),marks(333),new AllocationTargets(Map.of()));
        assertEquals(100,cash.projectedCash());assertEquals(0,cash.turnover());assertEquals(0,cash.driftAfterBps());
        var tooExpensive=RebalancePlanner.plan(0,0,100,Map.of(),marks(333),new AllocationTargets(Map.of("AAPL",10000)));
        assertEquals(100,tooExpensive.projectedCash());assertEquals(10000,tooExpensive.driftAfterBps());
    }
    @Test void rejectsMissingMarksAndZeroEquity(){
        assertThrows(IllegalArgumentException.class,()->RebalancePlanner.plan(0,0,100,Map.of(),Map.of(),new AllocationTargets(Map.of())));
        assertThrows(IllegalArgumentException.class,()->RebalancePlanner.plan(0,0,0,Map.of(),marks(100),new AllocationTargets(Map.of())));
    }
}
