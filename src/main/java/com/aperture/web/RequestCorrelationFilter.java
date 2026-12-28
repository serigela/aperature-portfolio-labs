package com.aperture.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Server-generated request correlation, independent of client order idempotency keys. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestCorrelationFilter extends OncePerRequestFilter {
    public static final String HEADER="X-Request-Id";
    public static final String MDC_KEY="requestId";

    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
        throws ServletException,IOException {
        // Never trust incoming IDs in logs or reflect arbitrary header content.
        String id=UUID.randomUUID().toString();
        String previous=MDC.get(MDC_KEY);
        response.setHeader(HEADER,id);
        MDC.put(MDC_KEY,id);
        try{chain.doFilter(request,response);}
        finally{
            if(previous==null)MDC.remove(MDC_KEY);
            else MDC.put(MDC_KEY,previous);
        }
    }
}
