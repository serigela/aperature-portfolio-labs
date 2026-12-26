package com.aperture.domain;

import org.junit.jupiter.api.Test;
import static com.aperture.domain.PortfolioMath.Side.*;
import static org.junit.jupiter.api.Assertions.*;

class OrderConstraintsTest {
    @Test void buySizingRoundsDownAndNeverExceedsOrderCap(){
        assertEquals(3,OrderConstraints.maximum(1000,0,300,buy));
        assertEquals(0,OrderConstraints.maximum(299,0,300,buy));
        assertEquals(100_000,OrderConstraints.maximum(Long.MAX_VALUE,0,1,buy));
    }
    @Test void sellsUseInventoryAndRejectInvalidInputs(){
        assertEquals(12,OrderConstraints.maximum(0,12,100,sell));
        assertEquals(100_000,OrderConstraints.maximum(0,150_000,100,sell));
        assertFalse(OrderConstraints.validQuantity(0));assertTrue(OrderConstraints.validQuantity(100_000));
        assertFalse(OrderConstraints.validQuantity(100_001));
        assertThrows(IllegalArgumentException.class,()->OrderConstraints.maximum(10,0,0,buy));
    }
}
