package com.aperture.domain;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ExecutionCsvTest {
    @Test void writesExactCentsAndUtcTimestamp(){
        var f=new ExecutionReport.Fill(7,"order-7","AAPL",PortfolioMath.Side.sell,2,1234,2468,-55,0);
        var text=ExecutionCsv.encode(List.of(f));
        assertTrue(text.contains("7,\"order-7\",\"AAPL\",\"sell\",2,1234,2468,-55,\"1970-01-01T00:00:00Z\"\r\n"));
        assertEquals(2,text.lines().count());
    }
    @Test void quotesEmbeddedQuotesAndNeutralizesFormulaText(){
        assertEquals("\"a\"\"b\"",ExecutionCsv.text("a\"b"));
        assertEquals("\"'-formula\"",ExecutionCsv.text("-formula"));
        assertEquals("\"'  =1+1\"",ExecutionCsv.text("  =1+1"));
        assertEquals(1,ExecutionCsv.encode(List.of()).lines().count());
    }
}
