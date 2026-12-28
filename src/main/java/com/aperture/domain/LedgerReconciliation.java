package com.aperture.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.aperture.domain.PortfolioMath.Position;
import com.aperture.domain.PortfolioMath.Side;

/** Independently replay executions without mutating stored account state. */
public final class LedgerReconciliation {
    private LedgerReconciliation() {}
    public record Execution(String id,long seq,String symbol,Side side,long quantity,long price,long total,long realized) {}
    public record Result(boolean reconciled,long cash,long realized,List<String> discrepancies) {}

    public static Result replay(List<Execution> executions,long storedCash,long storedRealized,long storedSeq,
                                Map<String,Position> storedPositions) {
        long cash=PortfolioMath.STARTING_CASH, realized=0, expectedSeq=1;
        var positions=new TreeMap<String,Position>();
        var issues=new ArrayList<String>();
        for (var execution:executions) {
            if (execution.seq()!=expectedSeq)
                issues.add("Sequence gap: expected "+expectedSeq+", found "+execution.seq());
            expectedSeq++;
            try {
                var fill=PortfolioMath.execute(cash,positions.getOrDefault(execution.symbol(),new Position(0,0)),
                    execution.side(),execution.quantity(),execution.price());
                long nextRealized=Math.addExact(realized,fill.realized());
                cash=fill.cash();
                realized=nextRealized;
                if (fill.position().qty()==0) positions.remove(execution.symbol());
                else positions.put(execution.symbol(),fill.position());
                if (fill.total()!=execution.total()||fill.realized()!=execution.realized())
                    issues.add("Fill "+execution.id()+" differs from replay");
            } catch (IllegalArgumentException|ArithmeticException invalid) {
                issues.add("Invalid ledger fill "+execution.id()+": "+invalid.getMessage());
                return new Result(false,cash,realized,List.copyOf(issues));
            }
        }
        if (cash!=storedCash) issues.add("Cash differs from ledger replay");
        if (realized!=storedRealized) issues.add("Realized P&L differs from ledger replay");
        if (!positions.equals(storedPositions)) issues.add("Positions differ from ledger replay");
        if (executions.size()!=storedSeq) issues.add("Sequence count differs from ledger length");
        return new Result(issues.isEmpty(),cash,realized,List.copyOf(issues));
    }
}
