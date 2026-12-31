package com.aperture.web;

import com.aperture.domain.Instrument;
import com.aperture.service.PortfolioService;
import com.aperture.service.RiskProjectionService;
import com.aperture.service.AccountingComparisonService;
import com.aperture.service.OrderPreviewService;
import com.aperture.service.ExecutionReportService;
import com.aperture.domain.ExecutionFilter;
import com.aperture.domain.ExecutionCsv;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class PortfolioController {
    private final PortfolioService service;
    private final RiskProjectionService projections;
    private final AccountingComparisonService accounting;
    private final OrderPreviewService previews;
    private final ExecutionReportService executionReports;
    public PortfolioController(PortfolioService service, RiskProjectionService projections, AccountingComparisonService accounting, OrderPreviewService previews, ExecutionReportService executionReports){
        this.service=service;this.projections=projections;this.accounting=accounting;this.previews=previews;this.executionReports=executionReports;
    }
    public record FeedCommand(Boolean running, Double volatility){}
    @GetMapping("/instruments") public List<Instrument> instruments(){return Instrument.UNIVERSE;}
    @GetMapping("/portfolio") public PortfolioService.State portfolio(@RequestParam(defaultValue="true") boolean includeTransactions){return service.snapshot(includeTransactions);}
    @GetMapping("/ledger") public PortfolioService.LedgerPage ledger(
        @RequestParam(required=false) Long beforeSeq, @RequestParam(defaultValue="50") int limit,
        @RequestParam(required=false) String symbol,
        @RequestParam(required=false) com.aperture.domain.PortfolioMath.Side side) {
        return service.ledger(beforeSeq,limit,symbol,side);
    }
    @GetMapping("/executions/report") public ExecutionReportService.Report executionReport(
        @RequestParam(required=false) Long fromSeq,@RequestParam(required=false) Long toSeq,
        @RequestParam(required=false) String symbol,@RequestParam(required=false) com.aperture.domain.PortfolioMath.Side side){
        return executionReports.report(new ExecutionFilter(fromSeq,toSeq,symbol,side));
    }
    @GetMapping("/executions/export") public ResponseEntity<String> exportExecutions(
        @RequestParam(required=false) Long fromSeq,@RequestParam(required=false) Long toSeq,
        @RequestParam(required=false) String symbol,@RequestParam(required=false) com.aperture.domain.PortfolioMath.Side side){
        var sample=executionReports.sample(new ExecutionFilter(fromSeq,toSeq,symbol,side));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
            .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename("aperture-executions.csv").build().toString())
            .body(ExecutionCsv.encode(sample.fills()));
    }
    @GetMapping("/accounting/comparison") public AccountingComparisonService.Comparison accounting(){return accounting.compare();}
    @GetMapping("/audit") public PortfolioService.Audit audit(){return service.reconcile();}
    @GetMapping("/risk") public PortfolioService.Risk risk(){return service.risk();}
    @GetMapping("/risk/projection") public RiskProjectionService.Projection projection(
        @RequestParam(defaultValue="10") int horizonTicks,
        @RequestParam(defaultValue="2000") int paths,
        @RequestParam(defaultValue="42") int seed) {
        return projections.project(horizonTicks,paths,seed);
    }
    public record StressCommand(int defaultBps, Map<String,Integer> sectorShocks){}
    @PostMapping("/risk/stress") public com.aperture.domain.StressScenario.Result stress(@RequestBody StressCommand command){
        return service.stress(command.defaultBps(),command.sectorShocks());
    }
    @GetMapping("/orders/preview") public OrderPreviewService.Preview preview(
        @RequestParam String symbol,@RequestParam com.aperture.domain.PortfolioMath.Side side,@RequestParam long qty){
        return previews.preview(symbol,side,qty);
    }
    @GetMapping("/orders/execution") public ResponseEntity<?> execution(@RequestParam String requestId){
        var fill=service.executionByRequestId(requestId);
        if(fill.isEmpty())return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CacheControl.noStore())
            .body(Map.of("error","No execution found in the current demo ledger"));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(fill.get());
    }
    @PostMapping("/orders") public ResponseEntity<PortfolioService.Transaction> order(@RequestBody PortfolioService.Order request){
        return ResponseEntity.ok(service.execute(request));
    }
    @PutMapping("/feed") public PortfolioService.State feed(@RequestBody FeedCommand command, @RequestParam(defaultValue="true") boolean includeTransactions){
        service.setFeed(command.running(),command.volatility());return service.snapshot(includeTransactions);
    }
    @PostMapping("/reset") public PortfolioService.State reset(@RequestHeader(value="X-Confirm-Reset",required=false) String confirmation, @RequestParam(defaultValue="true") boolean includeTransactions){
        if(!"RESET-DEMO".equals(confirmation))throw new IllegalArgumentException("Explicit demo reset confirmation required");
        service.reset();return service.snapshot(includeTransactions);
    }
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String,String>> malformedRequest() {
        return ResponseEntity.badRequest().body(Map.of("error","Invalid request body or parameter"));
    }
    @ExceptionHandler(IllegalArgumentException.class) public ResponseEntity<Map<String,String>> badOrder(IllegalArgumentException ex){
        return ResponseEntity.badRequest().body(Map.of("error",ex.getMessage()==null?"Invalid request":ex.getMessage()));
    }
    @ExceptionHandler(PortfolioService.OrderConflict.class) public ResponseEntity<Map<String,String>> conflict(PortfolioService.OrderConflict ex){
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error",ex.getMessage()));
    }
    @ExceptionHandler(ArithmeticException.class) public ResponseEntity<Map<String,String>> overflow(){
        return ResponseEntity.badRequest().body(Map.of("error","Transaction exceeds accounting limits"));
    }
}
