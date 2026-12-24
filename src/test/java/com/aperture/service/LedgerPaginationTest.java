package com.aperture.service;

import com.aperture.domain.PortfolioMath.Side;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:ledger;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "aperture.feed-enabled=false"
})
class LedgerPaginationTest {
    @Autowired PortfolioService service;
    @BeforeEach void reset(){service.reset();}
    @Test void cursorDoesNotRepeatRowsWhenNewFillArrives(){
        var first=service.ledger(null,2,null,null);
        assertEquals(2,first.items().size());
        assertNotNull(first.nextBeforeSeq());
        service.execute(new PortfolioService.Order("cursor-new","AAPL",Side.buy,1,null));
        var second=service.ledger(first.nextBeforeSeq(),2,null,null);
        assertTrue(second.items().stream().allMatch(t->t.seq()<first.nextBeforeSeq()));
        assertEquals(2,second.items().size());
        assertNotEquals(first.items(),second.items());
    }
    @Test void filtersAndLimits(){
        var page=service.ledger(null,50,"AAPL",Side.buy);
        assertEquals(1,page.items().size());
        assertNull(page.nextBeforeSeq());
        assertTrue(service.ledger(null,50,"AAPL",Side.sell).items().isEmpty());
        assertThrows(IllegalArgumentException.class,()->service.ledger(null,201,null,null));
        assertThrows(IllegalArgumentException.class,()->service.ledger(0L,10,null,null));
        assertThrows(IllegalArgumentException.class,()->service.ledger(null,10,"UNKNOWN",null));
    }
}
