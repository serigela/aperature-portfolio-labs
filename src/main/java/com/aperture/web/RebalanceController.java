package com.aperture.web;

import com.aperture.domain.AllocationTargets;
import com.aperture.domain.RebalancePlanner;
import com.aperture.service.PortfolioService;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/rebalance")
public class RebalanceController {
    private final PortfolioService portfolio;
    public RebalanceController(PortfolioService portfolio){this.portfolio=portfolio;}
    @PostMapping("/preview")
    public ResponseEntity<RebalancePlanner.Plan> preview(@RequestBody AllocationTargets targets){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(portfolio.rebalance(targets));
    }
    @ExceptionHandler({IllegalArgumentException.class,ArithmeticException.class,HttpMessageNotReadableException.class})
    public ResponseEntity<Map<String,String>> invalid(Exception ex){
        return ResponseEntity.badRequest().body(Map.of("error",ex instanceof IllegalArgumentException && ex.getMessage()!=null?ex.getMessage():"Invalid rebalance request"));
    }
}
