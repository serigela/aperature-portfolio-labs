package com.aperture.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LocalAccessConfiguration {
    @Bean
    LocalAccessSettings localAccessSettings(
        @Value("${aperture.auth-enabled:false}") boolean enabled,
        @Value("${aperture.owner-name:owner}") String ownerName,
        @Value("${aperture.owner-password:}") String ownerPassword,
        @Value("${aperture.observer-name:observer}") String observerName,
        @Value("${aperture.observer-password:}") String observerPassword){
        return new LocalAccessSettings(enabled,ownerName,ownerPassword,observerName,observerPassword);
    }
}
