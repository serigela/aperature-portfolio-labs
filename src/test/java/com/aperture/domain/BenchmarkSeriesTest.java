package com.aperture.domain;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BenchmarkSeriesTest {
    @Test void base100UsesFirstMatchedTickAndCompoundsBothSeries(){
        var points=BenchmarkSeries.normalize(List.of(new BenchmarkAnalytics.Pair(101,.10,.05),new BenchmarkAnalytics.Pair(102,-.10,-.05)));
        assertEquals(100,points.getFirst().tick());assertEquals(100,points.getFirst().portfolioIndex(),1e-12);
        assertEquals(99,points.getLast().portfolioIndex(),1e-12);
        assertEquals(99.75,points.getLast().benchmarkIndex(),1e-12);
        assertTrue(BenchmarkSeries.normalize(List.of()).isEmpty());
    }
}
