package com.example.leaveflow.entity;

public enum LeaveType {
    ANNUAL("Annual Leave", "Paid time off for rest and personal activities"),
    SICK("Sick Leave", "Paid leave for health care and recovery"),
    CASUAL("Casual Leave", "Short leave for unforeseen personal matters"),
    UNPAID("Unpaid Leave", "Leave taken without standard daily pay");

    private final String displayName;
    private final String description;

    LeaveType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
