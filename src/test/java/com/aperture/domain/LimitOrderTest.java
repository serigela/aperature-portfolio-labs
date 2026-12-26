package com.aperture.domain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.aperture.domain.PortfolioMath.Side.*;

class LimitOrderTest {
    @Test void limitPriceIsAnInclusiveCeilingForBuyAndFloorForSell(){
        assertTrue(LimitOrder.marketable(buy,100,100));assertTrue(LimitOrder.marketable(buy,99,100));
        assertFalse(LimitOrder.marketable(buy,101,100));assertTrue(LimitOrder.marketable(sell,101,100));
        assertTrue(LimitOrder.marketable(sell,100,100));assertFalse(LimitOrder.marketable(sell,99,100));
    }
    @Test void validatesWholeSharesAndKnownInstrument(){
        assertDoesNotThrow(()->new LimitOrder.Request("id","AAPL",buy,1,100));
        assertThrows(IllegalArgumentException.class,()->new LimitOrder.Request("bad id","AAPL",buy,1,100));
        assertThrows(IllegalArgumentException.class,()->new LimitOrder.Request("id","BAD",buy,1,100));
        assertThrows(IllegalArgumentException.class,()->new LimitOrder.Request("id","AAPL",sell,0,100));
        assertThrows(IllegalArgumentException.class,()->new LimitOrder.Request("id","AAPL",buy,1,0));
    }
}
