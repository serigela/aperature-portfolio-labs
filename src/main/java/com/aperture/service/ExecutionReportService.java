package com.aperture.service;

import com.aperture.domain.*;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ExecutionReportService {
    private final PortfolioService portfolio;
    public ExecutionReportService(PortfolioService portfolio){this.portfolio=portfolio;}
    public record Sample(long asOfTick,long asOfSeq,long equityCents,ExecutionFilter filter,List<ExecutionReport.Fill> fills){}
    public record Report(long asOfTick,long asOfSeq,long equityCents,ExecutionFilter filter,ExecutionReport.Result report){}
    public Sample sample(ExecutionFilter filter){
        var s=portfolio.executionSample(filter);
        var fills=s.executions().stream().map(t->new ExecutionReport.Fill(t.seq(),t.id(),t.symbol(),t.side(),
            t.qty(),t.price(),t.total(),t.realized(),t.time())).toList();
        return new Sample(s.tick(),s.seq(),s.equity(),filter,fills);
    }
    public Report report(ExecutionFilter filter){
        var s=sample(filter);
        return new Report(s.asOfTick(),s.asOfSeq(),s.equityCents(),filter,ExecutionReport.summarize(s.fills()));
    }
}
