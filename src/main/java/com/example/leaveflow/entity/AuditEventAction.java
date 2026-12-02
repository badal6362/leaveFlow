package com.example.leaveflow.entity;

public enum AuditEventAction {
    REQUEST_CREATED("Leave Request Submitted"),
    REQUEST_APPROVED("Leave Request Approved"),
    REQUEST_REJECTED("Leave Request Rejected"),
    REQUEST_CANCELLED("Leave Request Cancelled"),
    BALANCE_ADJUSTED("Leave Balance Adjusted"),
    POLICY_UPDATED("Leave Policy Updated"),
    USER_CREATED("User Account Created"),
    USER_UPDATED("User Account Updated"),
    USER_STATUS_CHANGED("User Status Changed");

    private final String description;

    AuditEventAction(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
