package com.aperture.web;

import com.aperture.domain.LimitOrder;
import com.aperture.service.PortfolioService;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.Map;

@RestController
@RequestMapping("/api/limit-orders")
public class LimitOrderController {
    private final PortfolioService portfolio;
    public LimitOrderController(PortfolioService portfolio){this.portfolio=portfolio;}
    @PostMapping public LimitOrder.View place(@RequestBody LimitOrder.Request request){return portfolio.placeLimit(request);}
    @GetMapping public LimitOrder.Page page(@RequestParam(required=false) Long beforeSeq,
        @RequestParam(defaultValue="50") int limit,@RequestParam(required=false) LimitOrder.Status status){
        return portfolio.limitPage(beforeSeq,limit,status);
    }
    @GetMapping("/audit") public com.aperture.domain.LimitOrderAudit.Result audit(){return portfolio.auditLimits();}
    @GetMapping("/{id}") public LimitOrder.View get(@PathVariable String id){return portfolio.limitOrder(id);}
    @PostMapping("/{id}/cancel") public LimitOrder.View cancel(@PathVariable String id){return portfolio.cancelLimit(id);}
    @ExceptionHandler({IllegalArgumentException.class,HttpMessageNotReadableException.class,MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String,String>> invalid(Exception ex){
        return ResponseEntity.badRequest().body(Map.of("error",ex instanceof IllegalArgumentException && ex.getMessage()!=null?ex.getMessage():"Invalid limit order request"));
    }
    @ExceptionHandler(PortfolioService.OrderConflict.class)
    public ResponseEntity<Map<String,String>> conflict(PortfolioService.OrderConflict ex){
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error",ex.getMessage()));
    }
}
