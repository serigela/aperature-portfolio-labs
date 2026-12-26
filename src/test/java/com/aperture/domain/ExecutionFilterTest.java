package com.aperture.domain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExecutionFilterTest {
    @Test void validatesRangeAndKnownInstruments(){
        var r=new ExecutionFilter(1L,5L,"AAPL",PortfolioMath.Side.buy);
        assertEquals(1L,r.fromSeq().longValue());assertEquals(5L,r.toSeq().longValue());
        assertDoesNotThrow(()->new ExecutionFilter(null,null,null,null));
        assertThrows(IllegalArgumentException.class,()->new ExecutionFilter(5L,1L,null,null));
        assertThrows(IllegalArgumentException.class,()->new ExecutionFilter(0L,null,null,null));
        assertThrows(IllegalArgumentException.class,()->new ExecutionFilter(null,null,"UNKNOWN",null));
    }
}
