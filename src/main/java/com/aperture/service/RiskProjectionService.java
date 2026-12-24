package com.aperture.service;

import com.aperture.domain.BootstrapRisk;
import org.springframework.stereotype.Service;

/** Coordinates a consistent market sample with a CPU-only, bounded risk calculation. */
@Service
public class RiskProjectionService {
    private final PortfolioService portfolio;
    public RiskProjectionService(PortfolioService portfolio) { this.portfolio = portfolio; }
    public record Projection(long asOfTick, long equityCents, BootstrapRisk.Result distribution) {}

    public Projection project(int horizonTicks, int paths, int seed) {
        var settings = new BootstrapRisk.Settings(horizonTicks, paths, seed);
        // riskSample is called through the Spring proxy, so its transaction has
        // completed before the computational work begins.
        var sample = portfolio.riskSample();
        return new Projection(sample.tick(), sample.equity(), BootstrapRisk.simulate(sample.returns(), settings));
    }
}
