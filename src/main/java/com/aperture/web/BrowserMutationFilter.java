package com.aperture.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.Set;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Local browser safety boundary, not a replacement for authentication or CSRF tokens. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE+3)
public class BrowserMutationFilter extends OncePerRequestFilter {
    private static final Set<String> SAFE=Set.of("GET","HEAD","OPTIONS");
    @Override protected boolean shouldNotFilter(HttpServletRequest request){
        // Apply to all unsafe methods; avoid relying on raw path matching before MVC normalization.
        return SAFE.contains(request.getMethod());
    }

    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
        throws ServletException,IOException {
        String site=request.getHeader("Sec-Fetch-Site"),origin=request.getHeader("Origin");
        if(("cross-site".equalsIgnoreCase(site)||"same-site".equalsIgnoreCase(site))
            ||(origin!=null&&!sameOrigin(origin,request))){
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Cross-origin browser mutation denied\"}");
            return;
        }
        chain.doFilter(request,response);
    }

    private static boolean sameOrigin(String origin,HttpServletRequest request){
        try {
            URI uri=URI.create(origin);
            if(uri.getScheme()==null||uri.getHost()==null||uri.getRawUserInfo()!=null||
                uri.getRawQuery()!=null||uri.getRawFragment()!=null||!uri.getRawPath().isEmpty())return false;
            String scheme=uri.getScheme();
            if(!scheme.equalsIgnoreCase("http")&&!scheme.equalsIgnoreCase("https"))return false;
            int port=uri.getPort()==-1?(scheme.equalsIgnoreCase("https")?443:80):uri.getPort();
            return scheme.equalsIgnoreCase(request.getScheme())&&uri.getHost().equalsIgnoreCase(request.getServerName())
                &&port==request.getServerPort();
        }catch(IllegalArgumentException invalid){return false;}
    }
}
