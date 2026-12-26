package com.aperture.domain;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ReturnAnalyticsTest {
    @Test void compoundsRatherThanAddsAndMeasuresDownside() {
        var r=ReturnAnalytics.summarize(List.of(.10,-.10));
        assertEquals(-.01,r.cumulativeReturn(),1e-12);
        assertEquals(0,r.meanReturn(),1e-12);
        assertEquals(Math.sqrt(.02),r.volatility(),1e-12);
        assertEquals(Math.sqrt(.005),r.downsideDeviation(),1e-12);
        assertEquals(.5,r.positiveFrequency(),1e-12);
        assertNull(r.historicalExpectedShortfall95());
    }
    @Test void reportsUndefinedRatiosAndBoundsInput() {
        var zero=ReturnAnalytics.summarize(Collections.nCopies(20,0.0));
        assertNull(zero.sharpe());assertNull(zero.sortino());
        assertEquals(0.0,zero.historicalExpectedShortfall95(),1e-12);
        assertNull(ReturnAnalytics.summarize(List.of()).sharpe());
        assertThrows(IllegalArgumentException.class,()->ReturnAnalytics.summarize(List.of(Double.NaN)));
        assertThrows(IllegalArgumentException.class,()->ReturnAnalytics.summarize(Collections.nCopies(301,0.0)));
    }
    @Test void expectedShortfallUsesWorstTailWithCeiling() {
        var values=new ArrayList<>(Collections.nCopies(20,.01));
        values.add(-.20);
        assertEquals(.095,ReturnAnalytics.summarize(values).historicalExpectedShortfall95(),1e-12);
    }
}
