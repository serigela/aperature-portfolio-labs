package com.aperture.domain;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class DrawdownAnalyticsTest {
    @Test void recoveryResetsCurrentDurationButPreservesHistoricWorst() {
        var r=DrawdownAnalytics.summarize(List.of(100L,80L,70L,110L,100L,110L,100L));
        assertEquals(.30,r.maximumDrawdown(),1e-12);
        assertEquals(1,r.underwaterTicks());assertEquals(2,r.longestUnderwaterTicks());
        assertEquals(0,r.peakIndex());assertEquals(2,r.troughIndex());
        assertEquals(10.0/110,r.currentDrawdown(),1e-12);
    }
    @Test void handlesFlatAndEmptyHistory() {
        assertNull(DrawdownAnalytics.summarize(List.of(100L,100L)).troughIndex());
        assertEquals(0,DrawdownAnalytics.summarize(List.of()).longestUnderwaterTicks());
    }
}
