package com.aperture.domain;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.aperture.domain.PortfolioMath.Side.*;

class LedgerReconciliationTest {
    @Test void replaysPartialSaleAndDetectsStoredBasisMismatch(){
        var rows=List.of(new LedgerReconciliation.Execution("buy",1,"AAPL",buy,3,101,303,0),
            new LedgerReconciliation.Execution("sell",2,"AAPL",sell,1,120,120,19));
        long cash=PortfolioMath.STARTING_CASH-183;
        assertTrue(LedgerReconciliation.replay(rows,cash,19,2,Map.of("AAPL",new PortfolioMath.Position(2,202))).reconciled());
        assertFalse(LedgerReconciliation.replay(rows,cash,19,2,Map.of("AAPL",new PortfolioMath.Position(2,201))).reconciled());
    }
    @Test void noticesExtremeSequenceAndInvalidFillWithoutOverflowing(){
        var row=new LedgerReconciliation.Execution("broken",Long.MAX_VALUE,"AAPL",buy,2,Long.MAX_VALUE,1,0);
        var result=LedgerReconciliation.replay(List.of(row),PortfolioMath.STARTING_CASH,0,1,Map.of());
        assertFalse(result.reconciled());
        assertTrue(result.discrepancies().stream().anyMatch(s->s.contains("Sequence gap")));
        assertTrue(result.discrepancies().stream().anyMatch(s->s.contains("Invalid ledger fill")));
        assertEquals(PortfolioMath.STARTING_CASH,result.cash());
    }
}
