package com.aperture.domain;

import org.junit.jupiter.api.Test;
import java.util.List;
import static com.aperture.domain.PortfolioMath.*;
import static org.junit.jupiter.api.Assertions.*;

class PortfolioMathTest {
    @Test void purchaseAndPartialExitPreserveCostBasis(){
        Fill first=execute(100_000,new Position(0,0),Side.buy,3,101);
        Fill second=execute(first.cash(),first.position(),Side.buy,2,149);
        assertEquals(new Position(5,601),second.position());
        Fill partial=execute(second.cash(),second.position(),Side.sell,2,200);
        assertEquals(new Position(3,361),partial.position());
        assertEquals(160,partial.realized());
        Fill rest=execute(partial.cash(),partial.position(),Side.sell,3,200);
        assertEquals(new Position(0,0),rest.position());
        assertEquals(399,partial.realized()+rest.realized());
        assertEquals(100_399,rest.cash());
    }
    @Test void rejectsInvalidOrders(){
        assertThrows(IllegalArgumentException.class,()->execute(100,new Position(0,0),Side.buy,2,100));
        assertThrows(IllegalArgumentException.class,()->execute(100,new Position(1,100),Side.sell,2,100));
        assertThrows(IllegalArgumentException.class,()->execute(100,new Position(0,0),Side.buy,0,100));
        assertThrows(ArithmeticException.class,()->execute(Long.MAX_VALUE,new Position(0,0),Side.buy,2,Long.MAX_VALUE));
    }
    @Test void riskDefinitions(){
        assertEquals(.2,maxDrawdown(List.of(100L,150L,120L)),1e-9);
        assertEquals(.02,historicalVar(List.of(.01,-.02,.005,-.01),.95),1e-9);
        assertEquals(0,sampleVolatility(List.of(.02)));
        assertEquals(Math.sqrt(.0002),sampleVolatility(List.of(.01,-.01)),1e-9);
    }
}
