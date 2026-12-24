package com.aperture.service;

import com.aperture.domain.LotAccounting;
import com.aperture.domain.PortfolioMath.Position;
import java.util.*;
import org.springframework.stereotype.Service;

/** FIFO is an analytical view, not an alternative execution or tax-accounting policy. */
@Service
public class AccountingComparisonService {
    private final PortfolioService portfolio;
    public AccountingComparisonService(PortfolioService portfolio) { this.portfolio=portfolio; }
    public record Comparison(long asOfTick, long asOfSeq, boolean balancesMatch, List<String> discrepancies,
                             LotAccounting.Result accounting) {}

    public Comparison compare() {
        // The Spring proxy releases the account lock after capturing the sample and before replay.
        var sample=portfolio.accountingSample();
        var executions=sample.executions().stream().map(t->new LotAccounting.Execution(t.seq(),t.symbol(),t.side(),t.qty(),t.price())).toList();
        var result=LotAccounting.compare(executions,sample.quotes());
        var mismatches=new ArrayList<String>();
        var replayed=new TreeMap<String,Position>();
        for(var row:result.rows()) if(row.quantity()>0)
            replayed.put(row.symbol(),new Position(row.quantity(),row.averageCost().basis()));
        if(!replayed.equals(sample.positions())) mismatches.add("Average-cost positions differ from stored balances");
        if(result.cash()!=sample.account().cash()) mismatches.add("Replay cash differs from stored balance");
        if(result.averageCost().realized()!=sample.account().realized()) mismatches.add("Replay realized P&L differs from stored balance");
        if(result.fillCount()!=sample.account().seq()) mismatches.add("Replay fill count differs from account sequence");
        return new Comparison(sample.account().tick(),sample.account().seq(),mismatches.isEmpty(),List.copyOf(mismatches),result);
    }
}
