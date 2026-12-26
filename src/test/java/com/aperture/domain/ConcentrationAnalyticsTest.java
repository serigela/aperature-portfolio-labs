package com.aperture.domain;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ConcentrationAnalyticsTest {
    @Test void equalBucketsAndSingleBucketHaveExpectedConcentration(){
        var equal=ConcentrationAnalytics.summarize(List.of(100L,100L,100L,100L,0L));
        assertEquals(.25,equal.hhi(),1e-12);assertEquals(4,equal.effectiveBuckets(),1e-12);
        assertEquals(4,equal.nonzeroBuckets());
        assertEquals(1,ConcentrationAnalytics.summarize(List.of(0L,200L)).hhi(),1e-12);
    }
    @Test void zeroAndNegativeExposure(){
        assertEquals(0,ConcentrationAnalytics.summarize(List.of(0L)).effectiveBuckets(),1e-12);
        assertThrows(IllegalArgumentException.class,()->ConcentrationAnalytics.summarize(List.of(-1L)));
    }
}
