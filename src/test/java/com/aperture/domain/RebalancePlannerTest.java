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
            new AllocationTargets(Map.of("MSFT",4500,"AAPL",2500)));
        assertEquals(3997,plan.equity());assertEquals(3000,plan.cashTargetBps());
        assertEquals(1665,plan.buyNotional());assertEquals(1998,plan.sellNotional());
        assertEquals(1333,plan.projectedCash());assertEquals(plan.currentCash()+plan.sellNotional()-plan.buyNotional(),plan.projectedCash());
        assertEquals(plan.equity(),plan.projectedCash()+plan.rows().stream().mapToLong(RebalancePlanner.Row::projectedValue).sum());
        assertTrue(plan.driftAfterBps()<plan.driftBeforeBps());assertEquals(3,plan.tick());
    }
    @Test void allCashAndUnattainableShareTargets(){
        var cash=RebalancePlanner.plan(0,0,100,Map.of(),marks(333),new AllocationTargets(Map.of()));
        assertEquals(100,cash.projectedCash());assertEquals(0,cash.turnover());assertEquals(0,cash.driftAfterBps());
        var tooExpensive=RebalancePlanner.plan(0,0,100,Map.of(),marks(333),new AllocationTargets(Map.of("AAPL",10000)));
        assertEquals(100,tooExpensive.projectedCash());assertEquals(10000,tooExpensive.driftAfterBps());
    }
    @Test void randomizedPlansConserveEquityAndRespectCashFloor(){
        var rng=new Random(42);
        for(int i=0;i<100;i++){
            long cash=1+rng.nextInt(100000),price=1+rng.nextInt(1000);
            int a=rng.nextInt(10001),b=rng.nextInt(10001-a);
            var targets=new AllocationTargets(Map.of("AAPL",a,"SPY",b));
            var plan=RebalancePlanner.plan(i,i,cash,Map.of("AAPL",new PortfolioMath.Position(rng.nextInt(100),0)),marks(price),targets);
            assertEquals(plan.equity(),plan.projectedCash()+plan.rows().stream().mapToLong(RebalancePlanner.Row::projectedValue).sum());
            assertEquals(cash+plan.sellNotional()-plan.buyNotional(),plan.projectedCash());
            assertTrue(plan.projectedCash()*10000>=plan.equity()*targets.cashBps());
            assertTrue(plan.rows().stream().allMatch(r->r.projectedValue()*10000<=plan.equity()*r.targetBps()));
        }
    }
    @Test void rejectsMissingMarksAndZeroEquity(){
        assertThrows(IllegalArgumentException.class,()->RebalancePlanner.plan(0,0,100,Map.of(),Map.of(),new AllocationTargets(Map.of())));
        assertThrows(IllegalArgumentException.class,()->RebalancePlanner.plan(0,0,0,Map.of(),marks(100),new AllocationTargets(Map.of())));
    }
}
