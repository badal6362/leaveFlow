package com.example.leaveflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "leave_policies")
public class LeavePolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "leave_type", nullable = false, unique = true, length = 30)
    private LeaveType leaveType;

    @Column(name = "default_allocated_days", nullable = false)
    private Integer defaultAllocatedDays;

    @Column(name = "exclude_weekends", nullable = false)
    private boolean excludeWeekends = false;

    @Column(name = "exclude_holidays", nullable = false)
    private boolean excludeHolidays = false;

    @Column(name = "max_consecutive_days")
    private Integer maxConsecutiveDays;

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    public LeavePolicy() {
    }

    public LeavePolicy(LeaveType leaveType, Integer defaultAllocatedDays, boolean excludeWeekends,
                       Integer maxConsecutiveDays, String description, boolean active) {
        this(leaveType, defaultAllocatedDays, excludeWeekends, false, maxConsecutiveDays, description, active);
    }

    public LeavePolicy(LeaveType leaveType, Integer defaultAllocatedDays, boolean excludeWeekends,
                       boolean excludeHolidays, Integer maxConsecutiveDays, String description, boolean active) {
        this.leaveType = leaveType;
        this.defaultAllocatedDays = defaultAllocatedDays;
        this.excludeWeekends = excludeWeekends;
        this.excludeHolidays = excludeHolidays;
        this.maxConsecutiveDays = maxConsecutiveDays;
        this.description = description;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LeaveType getLeaveType() {
        return leaveType;
    }

    public void setLeaveType(LeaveType leaveType) {
        this.leaveType = leaveType;
    }

    public Integer getDefaultAllocatedDays() {
        return defaultAllocatedDays;
    }

    public void setDefaultAllocatedDays(Integer defaultAllocatedDays) {
        this.defaultAllocatedDays = defaultAllocatedDays;
    }

    public boolean isExcludeWeekends() {
        return excludeWeekends;
    }

    public void setExcludeWeekends(boolean excludeWeekends) {
        this.excludeWeekends = excludeWeekends;
    }

    public boolean isExcludeHolidays() {
        return excludeHolidays;
    }

    public void setExcludeHolidays(boolean excludeHolidays) {
        this.excludeHolidays = excludeHolidays;
    }

    public Integer getMaxConsecutiveDays() {
        return maxConsecutiveDays;
    }

    public void setMaxConsecutiveDays(Integer maxConsecutiveDays) {
        this.maxConsecutiveDays = maxConsecutiveDays;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
