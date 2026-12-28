package com.aperture.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Defense against browser DNS-rebinding via an unexpected Host, not a network firewall. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE+2)
public class LocalHostFilter extends OncePerRequestFilter {
    private static final Set<String> EXPECTED=Set.of("localhost","127.0.0.1","::1","[::1]",
        "0:0:0:0:0:0:0:1","[0:0:0:0:0:0:0:1]");
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
        throws ServletException,IOException {
        String host=request.getServerName();
        if(host==null||!EXPECTED.contains(host.toLowerCase(Locale.ROOT))){
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.setHeader("Cache-Control","no-store");
            response.getWriter().write("{\"error\":\"Only local simulator hostnames are accepted\"}");
            return;
        }
        chain.doFilter(request,response);
    }
}
