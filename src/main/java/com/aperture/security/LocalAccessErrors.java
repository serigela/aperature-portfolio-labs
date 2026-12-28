package com.aperture.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/** Stable local API failures. Never serialize exception messages, principal names or credentials. */
final class LocalAccessErrors {
    private LocalAccessErrors(){}
    static AuthenticationEntryPoint authenticationRequired(){
        return (request,response,failure)->{
            response.setHeader("WWW-Authenticate","Basic realm=\"Aperture local simulator\"");
            json(response,HttpServletResponse.SC_UNAUTHORIZED,"Local authentication required");
        };
    }
    static AccessDeniedHandler forbidden(){
        return (request,response,failure)->json(response,HttpServletResponse.SC_FORBIDDEN,
            "Access denied or session verification expired");
    }
    private static void json(HttpServletResponse response,int status,String message)throws IOException{
        response.setStatus(status);
        response.setContentType("application/json");
        response.setHeader("Cache-Control","no-store");
        response.getWriter().write("{\"error\":\""+message+"\"}");
    }
}
