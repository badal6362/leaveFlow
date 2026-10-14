package com.example.leaveflow.dto.api;

import com.example.leaveflow.entity.LeaveRequest;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class LeaveRequestResponseDto {

    private Long id;
    private Long employeeId;
    private String employeeName;
    private String employeeEmail;
    private String leaveType;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer daysRequested;
    private String reason;
    private String status;
    private String managerComment;
    private String reviewedByName;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;
    private LocalDateTime cancelledAt;

    public LeaveRequestResponseDto() {
    }

    public LeaveRequestResponseDto(LeaveRequest req) {
        this.id = req.getId();
        this.employeeId = req.getEmployee().getId();
        this.employeeName = req.getEmployee().getFullName();
        this.employeeEmail = req.getEmployee().getEmail();
        this.leaveType = req.getLeaveType().name();
        this.startDate = req.getStartDate();
        this.endDate = req.getEndDate();
        this.daysRequested = req.getDaysRequested();
        this.reason = req.getReason();
        this.status = req.getStatus().name();
        this.managerComment = req.getManagerComment();
        this.reviewedByName = req.getReviewedBy() != null ? req.getReviewedBy().getFullName() : null;
        this.createdAt = req.getCreatedAt();
        this.reviewedAt = req.getReviewedAt();
        this.cancelledAt = req.getCancelledAt();
    }

    public Long getId() {
        return id;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public String getEmployeeEmail() {
        return employeeEmail;
    }

    public String getLeaveType() {
        return leaveType;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public Integer getDaysRequested() {
        return daysRequested;
    }

    public String getReason() {
        return reason;
    }

    public String getStatus() {
        return status;
    }

    public String getManagerComment() {
        return managerComment;
    }

    public String getReviewedByName() {
        return reviewedByName;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }
}
