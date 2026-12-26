package com.aperture.domain;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class RollingPerformanceTest {
    @Test void usesMostRecentReturnsAndNeverLabelsPartialHistoryAsComplete() {
        var history=new ArrayList<>(Collections.nCopies(20,-.05));
        history.addAll(Collections.nCopies(10,.01));
        var windows=RollingPerformance.windows(history);
        assertEquals(Math.pow(1.01,10)-1,windows.get(0).cumulativeReturn(),1e-12);
        assertEquals(Math.pow(.95,20)*Math.pow(1.01,10)-1,windows.get(1).cumulativeReturn(),1e-12);
        assertEquals(30,windows.get(2).available());
        assertNull(windows.get(2).cumulativeReturn());
        assertNull(windows.get(3).volatility());
    }
}
