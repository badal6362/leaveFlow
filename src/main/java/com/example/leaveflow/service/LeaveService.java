package com.example.leaveflow.service;

import com.example.leaveflow.dto.LeaveBalanceDto;
import com.example.leaveflow.dto.LeaveRequestForm;
import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveRequestStatus;
import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.exception.InsufficientLeaveBalanceException;
import com.example.leaveflow.exception.InvalidLeaveRequestException;
import com.example.leaveflow.exception.InvalidStateTransitionException;
import com.example.leaveflow.exception.OverlappingLeaveRequestException;
import com.example.leaveflow.exception.ResourceNotFoundException;
import com.example.leaveflow.repository.LeaveBalanceRepository;
import com.example.leaveflow.repository.LeaveRequestRepository;
import com.example.leaveflow.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeaveService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final UserRepository userRepository;
    private final LeaveCalculationService leaveCalculationService;

    public LeaveService(LeaveRequestRepository leaveRequestRepository,
                        LeaveBalanceRepository leaveBalanceRepository,
                        UserRepository userRepository,
                        LeaveCalculationService leaveCalculationService) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.userRepository = userRepository;
        this.leaveCalculationService = leaveCalculationService;
    }

    /**
     * Creates a new leave request for the authenticated employee.
     */
    @Transactional
    public LeaveRequest createLeaveRequest(Long employeeId, LeaveRequestForm form) {
        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (employee.getRole() != Role.ROLE_EMPLOYEE) {
            throw new AccessDeniedException("Only employees can submit leave requests.");
        }

        // 1. Calculate and validate requested days
        int requestedDays = leaveCalculationService.calculateRequestedDays(form.getStartDate(), form.getEndDate());
        if (requestedDays <= 0) {
            throw new InvalidLeaveRequestException("Requested leave days must be at least 1 day.");
        }

        // 2. Check for overlapping PENDING or APPROVED requests for this employee
        List<LeaveRequest> overlapping = leaveRequestRepository.findOverlappingRequests(
                employee.getId(),
                form.getStartDate(),
                form.getEndDate(),
                Arrays.asList(LeaveRequestStatus.PENDING, LeaveRequestStatus.APPROVED)
        );

        if (!overlapping.isEmpty()) {
            LeaveRequest clash = overlapping.get(0);
            throw new OverlappingLeaveRequestException(String.format(
                    "You already have a %s leave request from %s to %s that overlaps with these dates.",
                    clash.getStatus(), clash.getStartDate(), clash.getEndDate()
            ));
        }

        // 3. Verify employee has an active balance record for the selected leave type
        LeaveBalance balance = leaveBalanceRepository.findByUserIdAndLeaveType(employee.getId(), form.getLeaveType())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No leave balance record found for leave type: " + form.getLeaveType().getDisplayName()));

        // Check if available balance is zero
        if (balance.getRemainingDays() <= 0) {
            throw new InsufficientLeaveBalanceException(String.format(
                    "You have 0 remaining days for %s. Current balance cannot accommodate new requests.",
                    form.getLeaveType().getDisplayName()
            ));
        }

        // 4. Save and return PENDING request
        LeaveRequest request = new LeaveRequest(
                employee,
                form.getLeaveType(),
                form.getStartDate(),
                form.getEndDate(),
                requestedDays,
                form.getReason().trim()
        );

        return leaveRequestRepository.save(request);
    }

    /**
     * Approves a pending leave request transactionally, deducting days from the employee's balance.
     */
    @Transactional
    public LeaveRequest approveRequest(Long requestId, Long managerId, String managerComment) {
        User manager = userRepository.findById(managerId)
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found with ID: " + managerId));

        if (manager.getRole() != Role.ROLE_MANAGER) {
            throw new AccessDeniedException("Only managers are authorized to approve leave requests.");
        }

        LeaveRequest request = leaveRequestRepository.findByIdWithDetails(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + requestId));

        // State machine rule: Only PENDING requests can transition
        if (request.getStatus() != LeaveRequestStatus.PENDING) {
            throw new InvalidStateTransitionException(String.format(
                    "Request #%d has already been processed (Current status: %s). Duplicate approval rejected.",
                    requestId, request.getStatus()
            ));
        }

        // Pessimistic write lock on balance record to prevent concurrent double-spend
        LeaveBalance balance = leaveBalanceRepository.findWithLockByUserIdAndLeaveType(
                request.getEmployee().getId(),
                request.getLeaveType()
        ).orElseThrow(() -> new ResourceNotFoundException("Leave balance record not found for employee."));

        // Validate sufficient balance
        if (balance.getRemainingDays() < request.getDaysRequested()) {
            throw new InsufficientLeaveBalanceException(String.format(
                    "Cannot approve request: Insufficient balance. Available: %d days, Requested: %d days.",
                    balance.getRemainingDays(), request.getDaysRequested()
            ));
        }

        // Deduct balance
        balance.setUsedDays(balance.getUsedDays() + request.getDaysRequested());
        leaveBalanceRepository.save(balance);

        // Update request state
        request.setStatus(LeaveRequestStatus.APPROVED);
        request.setReviewedBy(manager);
        request.setReviewedAt(LocalDateTime.now());
        if (managerComment != null && !managerComment.isBlank()) {
            request.setManagerComment(managerComment.trim());
        }

        return leaveRequestRepository.save(request);
    }

    /**
     * Rejects a pending leave request without altering the employee's balance.
     */
    @Transactional
    public LeaveRequest rejectRequest(Long requestId, Long managerId, String managerComment) {
        User manager = userRepository.findById(managerId)
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found with ID: " + managerId));

        if (manager.getRole() != Role.ROLE_MANAGER) {
            throw new AccessDeniedException("Only managers are authorized to reject leave requests.");
        }

        LeaveRequest request = leaveRequestRepository.findByIdWithDetails(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + requestId));

        // State machine rule: Only PENDING requests can transition
        if (request.getStatus() != LeaveRequestStatus.PENDING) {
            throw new InvalidStateTransitionException(String.format(
                    "Request #%d has already been processed (Current status: %s). Duplicate rejection rejected.",
                    requestId, request.getStatus()
            ));
        }

        // Update request state to REJECTED (zero balance deduction)
        request.setStatus(LeaveRequestStatus.REJECTED);
        request.setReviewedBy(manager);
        request.setReviewedAt(LocalDateTime.now());
        if (managerComment != null && !managerComment.isBlank()) {
            request.setManagerComment(managerComment.trim());
        }

        return leaveRequestRepository.save(request);
    }

    /**
     * Fetches request details with strict ownership verification.
     */
    @Transactional(readOnly = true)
    public LeaveRequest getRequestDetails(Long requestId, Long currentUserId, boolean isManager) {
        LeaveRequest request = leaveRequestRepository.findByIdWithDetails(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + requestId));

        if (!isManager && !request.getEmployee().getId().equals(currentUserId)) {
            throw new AccessDeniedException("You are not authorized to view another employee's leave request.");
        }

        return request;
    }

    /**
     * Retrieves all leave balances formatted for an employee dashboard.
     */
    @Transactional(readOnly = true)
    public List<LeaveBalanceDto> getEmployeeBalances(Long employeeId) {
        return leaveBalanceRepository.findByUserId(employeeId).stream()
                .map(LeaveBalanceDto::new)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves leave request history for an employee.
     */
    @Transactional(readOnly = true)
    public List<LeaveRequest> getEmployeeRequests(Long employeeId) {
        return leaveRequestRepository.findByEmployeeIdWithDetails(employeeId);
    }

    /**
     * Retrieves all pending leave requests for the manager dashboard.
     */
    @Transactional(readOnly = true)
    public List<LeaveRequest> getPendingRequests() {
        return leaveRequestRepository.findByStatusWithDetails(LeaveRequestStatus.PENDING);
    }

    /**
     * Fetches employee's current balance for a specific leave type (for manager review view).
     */
    @Transactional(readOnly = true)
    public LeaveBalance getEmployeeBalance(Long employeeId, com.example.leaveflow.entity.LeaveType leaveType) {
        return leaveBalanceRepository.findByUserIdAndLeaveType(employeeId, leaveType)
                .orElse(null);
    }
}
