package com.aperture.web;

import com.aperture.service.BenchmarkService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/benchmark")
public class BenchmarkController {
    private final BenchmarkService benchmark;
    public BenchmarkController(BenchmarkService benchmark){this.benchmark=benchmark;}
    @GetMapping public BenchmarkService.Report report(){return benchmark.report();}
}
