package com.aperture.security;

import com.aperture.web.LocalHostFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class LocalHostFilterTest {
    @Test void acceptsLoopbackNamesButNotReboundOrForwardedHosts() throws Exception{
        check("localhost",true);check("LOCALHOST",true);check("127.0.0.1",true);
        check("[::1]",true);check("::1",true);
        check("example.invalid",false);check("localhost.example.invalid",false);check("0.0.0.0",false);
    }
    private void check(String host,boolean allowed)throws Exception{
        var req=new MockHttpServletRequest("GET","/api/portfolio");
        req.setServerName(host);req.addHeader("X-Forwarded-Host","localhost");
        var response=new MockHttpServletResponse();var called=new AtomicBoolean();
        new LocalHostFilter().doFilter(req,response,(r,s)->called.set(true));
        assertEquals(allowed,called.get());
        assertEquals(allowed?200:403,response.getStatus());
    }
}
