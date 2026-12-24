package com.aperture.domain;

import java.util.*;
import org.junit.jupiter.api.Test;
import static com.aperture.domain.PortfolioMath.Side.*;
import static org.junit.jupiter.api.Assertions.*;

class LotAccountingTest {
    private LotAccounting.Execution trade(long seq, String symbol, PortfolioMath.Side side, long qty, long price) {
        return new LotAccounting.Execution(seq, symbol, side, qty, price);
    }

    @Test void partialSaleSpansLotsAndChangesProfitAttributionNotEquity() {
        var fills=List.of(trade(1,"A",buy,3,100),trade(2,"A",buy,2,200),trade(3,"A",sell,4,300));
        var r=LotAccounting.compare(fills,Map.of("A",250L));
        var row=r.rows().getFirst();
        assertEquals(1,row.quantity());
        assertEquals(200,row.fifo().basis());
        assertEquals(700,row.fifo().realized());
        assertEquals(50,row.fifo().unrealized());
        assertEquals(140,row.averageCost().basis());
        assertEquals(640,row.averageCost().realized());
        assertEquals(110,row.averageCost().unrealized());
        assertEquals(750,r.fifo().totalPnl());
        assertEquals(r.fifo().totalPnl(),r.averageCost().totalPnl());
        assertEquals(List.of(new LotAccounting.Lot(2,1,200)),row.openLots());
    }

    @Test void fullExitReleasesAllBasisEvenWhenAverageCostRounds() {
        var r=LotAccounting.compare(List.of(trade(1,"A",buy,3,101),trade(2,"A",buy,2,149),
            trade(3,"A",sell,2,200),trade(4,"A",sell,3,200)),Map.of());
        assertEquals(0,r.fifo().basis());
        assertEquals(0,r.averageCost().basis());
        assertEquals(399,r.fifo().realized());
        assertEquals(399,r.averageCost().realized());
        assertEquals(0,r.rows().getFirst().openLotCount());
    }

    @Test void multipleSymbolsRemainIndependentAndPreviewIsBounded() {
        var fills=new ArrayList<LotAccounting.Execution>();
        for(int i=1;i<=101;i++)fills.add(trade(i,"A",buy,1,i));
        fills.add(trade(102,"B",buy,3,100));
        fills.add(trade(103,"B",sell,1,200));
        var r=LotAccounting.compare(fills,Map.of("A",120L,"B",150L));
        assertEquals(101,r.rows().get(0).openLotCount());
        assertEquals(100,r.rows().get(0).openLots().size());
        assertEquals(2,r.rows().get(1).quantity());
        assertEquals(100,r.rows().get(1).fifo().realized());
        assertEquals(r.equity()-PortfolioMath.STARTING_CASH,r.fifo().totalPnl());
    }

    @Test void rejectsMalformedLedgerAndMissingMark() {
        assertThrows(IllegalArgumentException.class,()->LotAccounting.compare(List.of(trade(2,"A",buy,1,1)),Map.of("A",1L)));
        assertThrows(IllegalArgumentException.class,()->LotAccounting.compare(List.of(trade(1,"A",sell,1,1)),Map.of("A",1L)));
        assertThrows(IllegalArgumentException.class,()->LotAccounting.compare(List.of(trade(1,"A",buy,1,1)),Map.of()));
        assertThrows(IllegalArgumentException.class,()->LotAccounting.compare(Collections.nCopies(25_001,trade(1,"A",buy,1,1)),Map.of()));
    }

    @Test void emptyLedgerIsStartingCash() {
        var r=LotAccounting.compare(List.of(),Map.of());
        assertEquals(PortfolioMath.STARTING_CASH,r.equity());
        assertEquals(0,r.averageCost().totalPnl());
        assertTrue(r.rows().isEmpty());
    }
}
