package com.aperture.web;

import com.aperture.service.PerformanceService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/performance")
public class PerformanceController {
    private final PerformanceService performance;
    public PerformanceController(PerformanceService performance){this.performance=performance;}
    @GetMapping public PerformanceService.Report report(){return performance.report();}
}
