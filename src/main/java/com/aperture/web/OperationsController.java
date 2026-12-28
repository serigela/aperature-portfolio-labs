package com.aperture.web;

import com.aperture.service.ReconciliationMonitor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/operations")
public class OperationsController {
    private final ReconciliationMonitor monitor;
    public OperationsController(ReconciliationMonitor monitor){this.monitor=monitor;}

    @GetMapping("/reconciliation")
    public ResponseEntity<ReconciliationMonitor.View> reconciliation(){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(monitor.view());
    }
}
