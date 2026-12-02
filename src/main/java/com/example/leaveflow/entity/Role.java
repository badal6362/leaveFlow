package com.example.leaveflow.entity;

public enum Role {
    ROLE_EMPLOYEE("Employee"),
    ROLE_MANAGER("Manager"),
    ROLE_ADMIN("HR Administrator");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
