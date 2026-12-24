package com.aperture.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BootstrapRiskTest {
    @Test void constantLossCompoundsAndTailMatchesQuantile() {
        var r = BootstrapRisk.simulate(Collections.nCopies(20, -0.02), new BootstrapRisk.Settings(5, 100, 7));
        double expected = Math.pow(.98, 5) - 1;
        assertEquals(expected, r.p05(), 1e-12);
        assertEquals(expected, r.median(), 1e-12);
        assertEquals(expected, r.p95(), 1e-12);
        assertEquals(-expected, r.var95(), 1e-12);
        assertEquals(-expected, r.expectedShortfall95(), 1e-12);
        assertEquals(1.0, r.probabilityLoss());
    }
    @Test void neutralAndPositiveSamplesDoNotReportNegativeLosses() {
        for (double sample : new double[]{0, .01}) {
            var r = BootstrapRisk.simulate(Collections.nCopies(20, sample), new BootstrapRisk.Settings(2, 101, 1));
            assertEquals(0, r.var95());
            assertEquals(0, r.expectedShortfall95());
            assertEquals(0, r.probabilityLoss());
        }
    }
    @Test void fixedSeedReproducesDistributionAndTailOrdering() {
        List<Double> data = new ArrayList<>(Collections.nCopies(20, -.01));
        data.addAll(Collections.nCopies(20, .02));
        var settings = new BootstrapRisk.Settings(10, 2000, 42);
        var a = BootstrapRisk.simulate(data, settings);
        assertEquals(a, BootstrapRisk.simulate(data, settings));
        assertTrue(a.p05() <= a.median() && a.median() <= a.p95());
        assertTrue(a.expectedShortfall95() >= a.var95() - 1e-12);
        assertTrue(a.probabilityLoss() > 0 && a.probabilityLoss() < 1);
        assertEquals(40, a.observations());
    }
    @Test void exhaustedCapitalCannotGoBelowTotalLoss() {
        var r = BootstrapRisk.simulate(Collections.nCopies(20, -1.0), new BootstrapRisk.Settings(30, 100, 0));
        assertEquals(-1, r.p05());
        assertEquals(1, r.var95());
    }
    @Test void boundsAndInvalidObservationsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new BootstrapRisk.Settings(31, 100, 1));
        assertThrows(IllegalArgumentException.class, () -> new BootstrapRisk.Settings(1, 10_001, 1));
        assertThrows(IllegalArgumentException.class, () -> new BootstrapRisk.Settings(1, 99, 1));
        assertThrows(IllegalArgumentException.class, () -> new BootstrapRisk.Settings(0, 100, 1));
        assertThrows(IllegalArgumentException.class, () -> new BootstrapRisk.Settings(1, 100, -1));
        var valid = new BootstrapRisk.Settings(1, 100, 1);
        assertThrows(IllegalArgumentException.class, () -> BootstrapRisk.simulate(List.of(0.0), valid));
        assertThrows(IllegalArgumentException.class, () -> BootstrapRisk.simulate(Collections.nCopies(301, 0.0), valid));
        assertThrows(IllegalArgumentException.class, () -> BootstrapRisk.simulate(Collections.nCopies(20, Double.NaN), valid));
        assertThrows(IllegalArgumentException.class, () -> BootstrapRisk.simulate(Collections.nCopies(20, -1.1), valid));
    }
}
