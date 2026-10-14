package com.example.leaveflow.dto;

import com.example.leaveflow.entity.LeaveRequestStatus;
import com.example.leaveflow.entity.LeaveType;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public class LeaveRequestSearchCriteria {

    private String employeeQuery;
    private LeaveType leaveType;
    private LeaveRequestStatus status;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    public LeaveRequestSearchCriteria() {
    }

    public String getEmployeeQuery() {
        return employeeQuery;
    }

    public void setEmployeeQuery(String employeeQuery) {
        this.employeeQuery = employeeQuery;
    }

    public LeaveType getLeaveType() {
        return leaveType;
    }

    public void setLeaveType(LeaveType leaveType) {
        this.leaveType = leaveType;
    }

    public LeaveRequestStatus getStatus() {
        return status;
    }

    public void setStatus(LeaveRequestStatus status) {
        this.status = status;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }
}
