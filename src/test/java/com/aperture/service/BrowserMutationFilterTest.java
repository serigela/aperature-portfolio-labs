package com.aperture.service;

import com.aperture.web.BrowserMutationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class BrowserMutationFilterTest {
    @Test void blocksCrossOriginPortsOpaqueOriginsAndFetchMetadata() throws Exception{
        check("POST","https://example.invalid",null,false);
        check("POST","http://localhost:9090",null,false);
        check("POST","null",null,false);
        check("POST","http://localhost:8080/other",null,false);
        check("POST",null,"cross-site",false);
        check("POST",null,"same-site",false);
    }
    @Test void preservesSameOriginAndExplicitLocalCliAndSafeReads() throws Exception{
        check("POST","http://localhost:8080","same-origin",true);
        check("POST",null,null,true);
        check("GET","https://example.invalid","cross-site",true);
    }
    private void check(String method,String origin,String site,boolean allowed)throws Exception{
        var req=new MockHttpServletRequest(method,"/api/limit-orders/example/cancel");
        req.setScheme("http");req.setServerName("localhost");req.setServerPort(8080);
        if(origin!=null)req.addHeader("Origin",origin);
        if(site!=null)req.addHeader("Sec-Fetch-Site",site);
        var response=new MockHttpServletResponse();
        var called=new AtomicBoolean();
        new BrowserMutationFilter().doFilter(req,response,(r,s)->called.set(true));
        assertEquals(allowed,called.get());
        assertEquals(allowed?200:403,response.getStatus());
        if(!allowed)assertTrue(response.getContentAsString().contains("Cross-origin"));
    }
}
