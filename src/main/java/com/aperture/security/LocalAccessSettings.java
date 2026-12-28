package com.aperture.security;

import java.nio.charset.StandardCharsets;

/** Local teaching credentials. Deliberately not a record: do not generate a secret-bearing toString. */
public final class LocalAccessSettings {
    private final boolean enabled;
    private final String ownerName,ownerPassword,observerName,observerPassword;

    public LocalAccessSettings(boolean enabled,String ownerName,String ownerPassword,String observerName,String observerPassword){
        this.enabled=enabled;
        this.ownerName=ownerName;
        this.ownerPassword=ownerPassword;
        this.observerName=observerName;
        this.observerPassword=observerPassword;
        if(enabled){
            validateName(ownerName);validateName(observerName);
            validatePassword(ownerPassword);validatePassword(observerPassword);
            if(ownerName.equalsIgnoreCase(observerName))
                throw new IllegalArgumentException("Local owner and observer names must be distinct");
            if(ownerPassword.equals(observerPassword))
                throw new IllegalArgumentException("Local owner and observer credentials must be distinct");
        }
    }
    private static void validateName(String name){
        if(name==null||!name.matches("[A-Za-z0-9_-]{1,40}"))
            throw new IllegalArgumentException("Local usernames must contain 1–40 letters, digits, underscores or hyphens");
    }
    private static void validatePassword(String password){
        if(password==null||password.isBlank()||password.length()<16||
            password.getBytes(StandardCharsets.UTF_8).length>72)
            throw new IllegalArgumentException("Local passwords must contain at least 16 characters and at most 72 UTF-8 bytes");
    }
    public boolean enabled(){return enabled;}
    public String ownerName(){return ownerName;}
    String ownerPassword(){return ownerPassword;}
    public String observerName(){return observerName;}
    String observerPassword(){return observerPassword;}
}
