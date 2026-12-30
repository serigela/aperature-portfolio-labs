package com.aperture.security;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;

@Configuration
public class LocalSecurityConfiguration {
    @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder(12);}

    @Bean UserDetailsService localUsers(LocalAccessSettings settings,PasswordEncoder encoder){
        if(!settings.enabled())return new InMemoryUserDetailsManager();
        return new InMemoryUserDetailsManager(
            User.withUsername(settings.ownerName()).password(encoder.encode(settings.ownerPassword())).roles("OWNER").build(),
            User.withUsername(settings.observerName()).password(encoder.encode(settings.observerPassword())).roles("OBSERVER").build());
    }

    @Bean SecurityFilterChain localAccess(HttpSecurity http,LocalAccessSettings settings) throws Exception {
        http.formLogin(AbstractHttpConfigurer::disable).logout(AbstractHttpConfigurer::disable)
            .requestCache(AbstractHttpConfigurer::disable)
            .securityContext(context->context.securityContextRepository(new RequestAttributeSecurityContextRepository()));
        if(!settings.enabled()){
            // Backward-compatible, loopback-only educational mode. Browser origin guard remains active.
            http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth->auth.anyRequest().permitAll());
        }else{
            // Keep the standard session-backed CSRF protection for all unsafe verbs, including read-only POST previews.
            http.httpBasic(basic->basic.authenticationEntryPoint(LocalAccessErrors.authenticationRequired()))
                .exceptionHandling(errors->errors.authenticationEntryPoint(LocalAccessErrors.authenticationRequired())
                    .accessDeniedHandler(LocalAccessErrors.forbidden()))
                .authorizeHttpRequests(auth->auth
                    .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                    .requestMatchers("/actuator","/actuator/**").hasRole("OWNER")
                    .requestMatchers(HttpMethod.GET,"/","/index.html","/*.js","/*.css","/favicon.ico","/api/**").hasAnyRole("OWNER","OBSERVER")
                    .requestMatchers(HttpMethod.HEAD,"/","/index.html","/*.js","/*.css","/favicon.ico","/api/**").hasAnyRole("OWNER","OBSERVER")
                    .requestMatchers(HttpMethod.POST,"/api/rebalance/preview","/api/risk/stress").hasAnyRole("OWNER","OBSERVER")
                    .requestMatchers(HttpMethod.POST,"/api/orders","/api/limit-orders","/api/limit-orders/*/cancel","/api/reset","/api/events/projection/advance").hasRole("OWNER")
                    .requestMatchers(HttpMethod.PUT,"/api/feed").hasRole("OWNER")
                    .anyRequest().denyAll());
        }
        return http.build();
    }
}
