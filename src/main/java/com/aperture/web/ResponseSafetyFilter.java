package com.aperture.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Prevent stale API responses and common unintended browser embedding or MIME sniffing. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE+1)
public class ResponseSafetyFilter extends OncePerRequestFilter {
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
        throws ServletException,IOException {
        response.setHeader("X-Content-Type-Options","nosniff");
        response.setHeader("X-Frame-Options","DENY");
        response.setHeader("Referrer-Policy","no-referrer");
        String path=request.getRequestURI().substring(request.getContextPath().length());
        if(path.equals("/api")||path.startsWith("/api/"))
            response.setHeader("Cache-Control","no-store");
        chain.doFilter(request,response);
    }
}
