package com.example.leaveflow.entity;

public enum LeaveRequestStatus {
    PENDING("Pending", "warning"),
    APPROVED("Approved", "success"),
    REJECTED("Rejected", "danger"),
    CANCELLED("Cancelled", "secondary");

    private final String displayName;
    private final String badgeColor;

    LeaveRequestStatus(String displayName, String badgeColor) {
        this.displayName = displayName;
        this.badgeColor = badgeColor;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getBadgeColor() {
        return badgeColor;
    }
}
