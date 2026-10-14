package com.example.leaveflow.dto;

import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveType;

public class LeaveBalanceDto {

    private final LeaveType leaveType;
    private final String displayName;
    private final String description;
    private final int allocatedDays;
    private final int usedDays;
    private final int remainingDays;
    private final int usagePercentage;

    public LeaveBalanceDto(LeaveBalance balance) {
        this.leaveType = balance.getLeaveType();
        this.displayName = balance.getLeaveType().getDisplayName();
        this.description = balance.getLeaveType().getDescription();
        this.allocatedDays = balance.getAllocatedDays() != null ? balance.getAllocatedDays() : 0;
        this.usedDays = balance.getUsedDays() != null ? balance.getUsedDays() : 0;
        this.remainingDays = balance.getRemainingDays();
        this.usagePercentage = this.allocatedDays > 0
                ? (int) Math.round(((double) this.usedDays / this.allocatedDays) * 100)
                : 0;
    }

    public LeaveType getLeaveType() {
        return leaveType;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public int getAllocatedDays() {
        return allocatedDays;
    }

    public int getUsedDays() {
        return usedDays;
    }

    public int getRemainingDays() {
        return remainingDays;
    }

    public int getUsagePercentage() {
        return usagePercentage;
    }
}
