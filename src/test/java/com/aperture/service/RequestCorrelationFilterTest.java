package com.aperture.service;

import com.aperture.web.RequestCorrelationFilter;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class RequestCorrelationFilterTest {
    @Test void generatesIdsIgnoresUntrustedHeaderAndClearsMdc() throws Exception{
        var request=new MockHttpServletRequest("GET","/api/portfolio");
        request.addHeader(RequestCorrelationFilter.HEADER,"client-provided");
        var response=new MockHttpServletResponse();
        var filter=new RequestCorrelationFilter();
        filter.doFilter(request,response,(r,s)->{
            String id=response.getHeader(RequestCorrelationFilter.HEADER);
            assertNotEquals("client-provided",id);
            assertEquals(id,UUID.fromString(id).toString());
            assertEquals(id,MDC.get(RequestCorrelationFilter.MDC_KEY));
        });
        assertNull(MDC.get(RequestCorrelationFilter.MDC_KEY));
        var other=new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest(),other,(r,s)->{});
        assertNotEquals(response.getHeader(RequestCorrelationFilter.HEADER),other.getHeader(RequestCorrelationFilter.HEADER));
    }
    @Test void restoresPriorLogContextEvenWhenDispatchFails(){
        MDC.put(RequestCorrelationFilter.MDC_KEY,"outer");
        try{
            assertThrows(ServletException.class,()->new RequestCorrelationFilter().doFilter(
                new MockHttpServletRequest(),new MockHttpServletResponse(),(r,s)->{throw new ServletException("test");}));
            assertEquals("outer",MDC.get(RequestCorrelationFilter.MDC_KEY));
        }finally{MDC.remove(RequestCorrelationFilter.MDC_KEY);}
    }
}
