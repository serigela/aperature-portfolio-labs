package com.aperture.security;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LocalAccessSettingsTest {
    private static final String OWNER="test-owner-only-credential";
    private static final String OBSERVER="test-observer-only-credential";
    @Test void demoModeDoesNotRequireCredentials(){
        assertFalse(new LocalAccessSettings(false,"owner","","observer","").enabled());
    }
    @Test void validatesEnabledRolesWithoutExposingPasswords(){
        var settings=new LocalAccessSettings(true,"owner",OWNER,"observer",OBSERVER);
        assertTrue(settings.enabled());
        assertFalse(settings.toString().contains(OWNER));
        assertFalse(settings.toString().contains(OBSERVER));
        assertThrows(IllegalArgumentException.class,()->new LocalAccessSettings(true,"owner","","observer",OBSERVER));
        assertThrows(IllegalArgumentException.class,()->new LocalAccessSettings(true,"owner",OWNER,"OWNER",OBSERVER));
        assertThrows(IllegalArgumentException.class,()->new LocalAccessSettings(true,"owner",OWNER,"observer",OWNER));
        assertThrows(IllegalArgumentException.class,()->new LocalAccessSettings(true,"bad:name",OWNER,"observer",OBSERVER));
        assertThrows(IllegalArgumentException.class,()->new LocalAccessSettings(true,"owner","é".repeat(37),"observer",OBSERVER));
    }
}
