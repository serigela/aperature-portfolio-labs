package com.aperture.domain;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BenchmarkAnalyticsTest {
    @Test void matchedReturnsGivePerfectCorrelationAndKnownBeta(){
        var r=BenchmarkAnalytics.summarize(List.of(new BenchmarkAnalytics.Pair(7,.02,.01),
            new BenchmarkAnalytics.Pair(8,-.02,-.01),new BenchmarkAnalytics.Pair(9,.04,.02)));
        assertEquals(3,r.observations());assertEquals(7L,r.fromTick().longValue());
        assertEquals(2,r.beta(),1e-12);assertEquals(1,r.correlation(),1e-12);assertEquals(0,r.alpha(),1e-12);
        double p=1.02*.98*1.04,b=1.01*.99*1.02;
        assertEquals(p-1,r.portfolioCumulative(),1e-12);
        assertEquals(p-b,r.excessReturn(),1e-12);
        assertEquals(p/b-1,r.relativeWealthReturn(),1e-12);
        assertTrue(r.trackingError()>0);
    }
    @Test void identicalReturnsAndNoHistoryDoNotInventUndefinedRatios(){
        var same=BenchmarkAnalytics.summarize(List.of(new BenchmarkAnalytics.Pair(1,.01,.01),new BenchmarkAnalytics.Pair(2,-.02,-.02)));
        assertEquals(0,same.trackingError(),1e-12);assertNull(same.informationRatio());
        assertEquals(1,same.beta(),1e-12);
        var empty=BenchmarkAnalytics.summarize(List.of());assertNull(empty.portfolioCumulative());assertNull(empty.beta());
        var one=BenchmarkAnalytics.summarize(List.of(new BenchmarkAnalytics.Pair(3,.01,.01)));assertNull(one.trackingError());assertNull(one.beta());
    }
    @Test void gapsAndInvalidBenchmarkReturnsAreRejected(){
        assertThrows(IllegalArgumentException.class,()->BenchmarkAnalytics.summarize(List.of(new BenchmarkAnalytics.Pair(1,0,0),new BenchmarkAnalytics.Pair(3,0,0))));
        assertThrows(IllegalArgumentException.class,()->BenchmarkAnalytics.summarize(List.of(new BenchmarkAnalytics.Pair(1,0,-1))));
    }
}
