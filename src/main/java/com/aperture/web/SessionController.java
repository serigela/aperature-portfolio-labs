package com.aperture.web;

import com.aperture.security.LocalAccessSettings;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Current local capabilities and a session-bound, Spring-managed CSRF token. No credentials returned. */
@RestController
public class SessionController {
    private final LocalAccessSettings settings;
    public SessionController(LocalAccessSettings settings){this.settings=settings;}
    public record View(String mode,String username,String role,boolean canMutate,boolean canInspectActuator,
                       String csrfHeader,String csrfToken) {}

    @GetMapping("/api/session")
    public ResponseEntity<View> session(HttpServletRequest request){
        View view;
        if(!settings.enabled()){
            view=new View("DEMO",null,"DEMO",true,true,null,null);
        }else{
            var principal=request.getUserPrincipal();
            boolean owner=request.isUserInRole("OWNER");
            var csrf=(CsrfToken)request.getAttribute(CsrfToken.class.getName());
            if(principal==null||csrf==null||(!owner&&!request.isUserInRole("OBSERVER")))
                throw new IllegalStateException("Authenticated local session is unavailable");
            // Access the deferred token so the repository creates/saves it. The default XOR handler
            // masks the token for this response; the standard request handler decodes it on submission.
            view=new View("LOCAL_AUTH",principal.getName(),owner?"OWNER":"OBSERVER",owner,owner,
                csrf.getHeaderName(),csrf.getToken());
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(view);
    }
}
