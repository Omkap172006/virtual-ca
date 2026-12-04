package com.virtualca.model;

public enum Role {
    OWNER,
    ADMIN,
    MEMBER;

    public static boolean isValid(String role) {
        if (role == null) return false;
        for (Role r : values()) {
            if (r.name().equalsIgnoreCase(role.trim())) {
                return true;
            }
        }
        return false;
    }

    public static Role fromString(String role) {
        if (role == null) return MEMBER;
        for (Role r : values()) {
            if (r.name().equalsIgnoreCase(role.trim())) {
                return r;
            }
        }
        throw new IllegalArgumentException("Unknown role: " + role);
    }
}

