package com.aperture.domain;

import org.junit.jupiter.api.Test;
import static com.aperture.domain.PortfolioMath.Side.*;
import static org.junit.jupiter.api.Assertions.*;

class OrderPreviewTest {
    @Test void buyMatchesExactAccountingAndReportsIllustrativeWarnings(){
        var old=new PortfolioMath.Position(5,450);
        var preview=OrderPreview.calculate(500,1000,500,old,buy,5,100);
        assertTrue(preview.eligible());assertEquals(5,preview.maximumQuantity());
        var actual=PortfolioMath.execute(500,old,buy,5,100);
        assertEquals(actual.cash(),preview.impact().cashAfter());
        assertEquals(actual.position().cost(),preview.impact().basisAfter());
        assertEquals(1,preview.impact().positionWeightAfter(),1e-12);
        assertTrue(preview.impact().warnings().contains("CASH_UNDER_5_PERCENT"));
        assertTrue(preview.impact().warnings().contains("SECTOR_OVER_50_PERCENT"));
    }
    @Test void partialSaleUsesSameCentRoundingAsExecution(){
        var old=new PortfolioMath.Position(5,601);
        var r=OrderPreview.calculate(1000,2000,1000,old,sell,2,200);
        assertEquals(160,r.impact().realizedPnl());
        assertEquals(361,r.impact().basisAfter());
        assertEquals(1400,r.impact().cashAfter());
        assertEquals(.30,r.impact().sectorWeightAfter(),1e-12);
    }
    @Test void rejectedPreviewStillIncludesSizingInformation(){
        var p=new PortfolioMath.Position(1,100);
        var r=OrderPreview.calculate(100,200,100,p,buy,2,100);
        assertFalse(r.eligible());assertEquals(1,r.maximumQuantity());assertNull(r.impact());
        assertFalse(OrderPreview.calculate(100,200,100,p,sell,2,100).eligible());
        assertNull(OrderPreview.calculate(100,200,100,p,buy,0,100).notionalCents());
    }
}
