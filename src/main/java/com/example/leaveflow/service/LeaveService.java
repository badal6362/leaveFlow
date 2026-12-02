package com.example.leaveflow.service;

import com.example.leaveflow.dto.LeaveBalanceDto;
import com.example.leaveflow.dto.LeaveRequestForm;
import com.example.leaveflow.dto.LeaveRequestSearchCriteria;
import com.example.leaveflow.entity.AuditEventAction;
import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeavePolicy;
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
import com.example.leaveflow.repository.LeavePolicyRepository;
import com.example.leaveflow.repository.LeaveRequestRepository;
import com.example.leaveflow.repository.LeaveRequestSpecifications;
import com.example.leaveflow.repository.UserRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeaveService {

    private static final Logger log = LoggerFactory.getLogger(LeaveService.class);

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final UserRepository userRepository;
    private final LeaveCalculationService leaveCalculationService;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final LeavePolicyRepository leavePolicyRepository;

    public LeaveService(LeaveRequestRepository leaveRequestRepository,
            LeaveBalanceRepository leaveBalanceRepository,
            UserRepository userRepository,
            LeaveCalculationService leaveCalculationService,
            AuditService auditService,
            NotificationService notificationService,
            LeavePolicyRepository leavePolicyRepository) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.userRepository = userRepository;
        this.leaveCalculationService = leaveCalculationService;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.leavePolicyRepository = leavePolicyRepository;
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

        // 1. Fetch policy for this leave type (if configured) to enforce policy rules
        LeavePolicy policy = leavePolicyRepository != null
                ? leavePolicyRepository.findByLeaveType(form.getLeaveType()).orElse(null)
                : null;
        boolean excludeWeekends = (policy != null && policy.isActive()) && policy.isExcludeWeekends();
        boolean excludeHolidays = (policy != null && policy.isActive()) && policy.isExcludeHolidays();

        int requestedDays = excludeHolidays
                ? leaveCalculationService.calculateDays(form.getStartDate(), form.getEndDate(), excludeWeekends, true)
                : leaveCalculationService.calculateDays(form.getStartDate(), form.getEndDate(), excludeWeekends);
        if (requestedDays <= 0) {
            throw new InvalidLeaveRequestException((excludeWeekends || excludeHolidays)
                    ? "Requested leave duration results in 0 working days (dates span only non-working weekend or holiday days under active policy)."
                    : "Requested leave days must be at least 1 day.");
        }

        // Validate policy maximum consecutive days limit (if configured)
        if (policy != null && policy.isActive() && policy.getMaxConsecutiveDays() != null
                && requestedDays > policy.getMaxConsecutiveDays()) {
            throw new InvalidLeaveRequestException(String.format(
                    "Requested duration (%d days) exceeds maximum policy limit of %d consecutive days for %s.",
                    requestedDays, policy.getMaxConsecutiveDays(), form.getLeaveType().getDisplayName()));
        }

        // 2. Check for overlapping PENDING or APPROVED requests for this employee
        List<LeaveRequest> overlapping = leaveRequestRepository.findOverlappingRequests(
                employee.getId(),
                form.getStartDate(),
                form.getEndDate(),
                Arrays.asList(LeaveRequestStatus.PENDING, LeaveRequestStatus.APPROVED));

        if (!overlapping.isEmpty()) {
            LeaveRequest clash = overlapping.get(0);
            throw new OverlappingLeaveRequestException(String.format(
                    "You already have a %s leave request from %s to %s that overlaps with these dates.",
                    clash.getStatus(), clash.getStartDate(), clash.getEndDate()));
        }

        // 3. Verify employee has an active balance record for the selected leave type
        LeaveBalance balance = leaveBalanceRepository.findByUserIdAndLeaveType(employee.getId(), form.getLeaveType())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No leave balance record found for leave type: " + form.getLeaveType().getDisplayName()));

        // Check if available balance is zero
        if (balance.getRemainingDays() <= 0) {
            throw new InsufficientLeaveBalanceException(String.format(
                    "You have 0 remaining days for %s. Current balance cannot accommodate new requests.",
                    form.getLeaveType().getDisplayName()));
        }

        // 4. Save and return PENDING request
        LeaveRequest request = new LeaveRequest(
                employee,
                form.getLeaveType(),
                form.getStartDate(),
                form.getEndDate(),
                requestedDays,
                form.getReason().trim());

        LeaveRequest saved = leaveRequestRepository.save(request);

        // 5. Transactional Audit Log
        if (auditService != null) {
            auditService.recordEvent(
                    employee.getEmail(),
                    employee.getRole().name(),
                    AuditEventAction.REQUEST_CREATED,
                    "LEAVE_REQUEST",
                    saved.getId(),
                    String.format("Submitted %s request #%d for %d days (%s to %s)",
                            form.getLeaveType().getDisplayName(), saved.getId(), requestedDays,
                            form.getStartDate(), form.getEndDate()));
        }

        // 6. Notify Managers
        if (notificationService != null) {
            List<User> managers = userRepository.findByRole(Role.ROLE_MANAGER);
            for (User mgr : managers) {
                notificationService.sendNotification(
                        mgr,
                        "New Leave Request Pending",
                        String.format("%s submitted a %s request for %d days.",
                                employee.getFullName(), form.getLeaveType().getDisplayName(), requestedDays),
                        "/manager/requests/" + saved.getId() + "/review");
            }
        }

        return saved;
    }

    /**
     * Approves a pending leave request transactionally, deducting days from the
     * employee's balance.
     */
    @Transactional
    public LeaveRequest approveRequest(Long requestId, Long managerId, String managerComment) {
        User manager = userRepository.findById(managerId)
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found with ID: " + managerId));

        if (manager.getRole() != Role.ROLE_MANAGER && manager.getRole() != Role.ROLE_ADMIN) {
            throw new AccessDeniedException(
                    "Only managers or HR administrators are authorized to approve leave requests.");
        }

        LeaveRequest request = leaveRequestRepository.findByIdWithDetails(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + requestId));

        // State machine rule: Only PENDING requests can transition to APPROVED
        if (request.getStatus() != LeaveRequestStatus.PENDING) {
            throw new InvalidStateTransitionException(String.format(
                    "Request #%d has already been processed (Current status: %s). Duplicate approval rejected.",
                    requestId, request.getStatus()));
        }

        // Pessimistic write lock on balance record to prevent concurrent double-spend
        LeaveBalance balance = leaveBalanceRepository.findWithLockByUserIdAndLeaveType(
                request.getEmployee().getId(),
                request.getLeaveType())
                .orElseThrow(() -> new ResourceNotFoundException("Leave balance record not found for employee."));

        // Validate sufficient balance
        if (balance.getRemainingDays() < request.getDaysRequested()) {
            throw new InsufficientLeaveBalanceException(String.format(
                    "Cannot approve request: Insufficient balance. Available: %d days, Requested: %d days.",
                    balance.getRemainingDays(), request.getDaysRequested()));
        }

        // Deduct balance
        int oldUsed = balance.getUsedDays();
        balance.setUsedDays(oldUsed + request.getDaysRequested());
        LeaveBalance savedBalance = leaveBalanceRepository.save(balance);

        // Update request state
        request.setStatus(LeaveRequestStatus.APPROVED);
        request.setReviewedBy(manager);
        request.setReviewedAt(LocalDateTime.now());
        if (managerComment != null && !managerComment.isBlank()) {
            request.setManagerComment(managerComment.trim());
        }

        LeaveRequest saved = leaveRequestRepository.save(request);

        // Transactional Audit Trail
        if (auditService != null) {
            auditService.recordEvent(
                    manager.getEmail(),
                    manager.getRole().name(),
                    AuditEventAction.REQUEST_APPROVED,
                    "LEAVE_REQUEST",
                    saved.getId(),
                    String.format("Approved request #%d for %s (%d days)",
                            saved.getId(), saved.getEmployee().getFullName(), saved.getDaysRequested()));

            auditService.recordEvent(
                    manager.getEmail(),
                    manager.getRole().name(),
                    AuditEventAction.BALANCE_ADJUSTED,
                    "LEAVE_BALANCE",
                    balance.getId(),
                    String.format("Deducted %d days from %s balance. Used: %d -> %d, Remaining: %d",
                            saved.getDaysRequested(), saved.getLeaveType().getDisplayName(),
                            oldUsed, balance.getUsedDays(), balance.getRemainingDays()));
        }

        // In-App Notification to Employee
        if (notificationService != null) {
            notificationService.sendNotification(
                    saved.getEmployee(),
                    "Leave Request Approved",
                    String.format("Your %s request #%d (%d days) has been approved by %s.",
                            saved.getLeaveType().getDisplayName(), saved.getId(),
                            saved.getDaysRequested(), manager.getFullName()),
                    "/leave-requests/" + saved.getId());
        }

        return saved;
    }

    /**
     * Rejects a pending leave request without altering the employee's balance.
     */
    @Transactional
    public LeaveRequest rejectRequest(Long requestId, Long managerId, String managerComment) {
        User manager = userRepository.findById(managerId)
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found with ID: " + managerId));

        if (manager.getRole() != Role.ROLE_MANAGER && manager.getRole() != Role.ROLE_ADMIN) {
            throw new AccessDeniedException(
                    "Only managers or HR administrators are authorized to reject leave requests.");
        }

        LeaveRequest request = leaveRequestRepository.findByIdWithDetails(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + requestId));

        // State machine rule: Only PENDING requests can transition to REJECTED
        if (request.getStatus() != LeaveRequestStatus.PENDING) {
            throw new InvalidStateTransitionException(String.format(
                    "Request #%d has already been processed (Current status: %s). Duplicate rejection rejected.",
                    requestId, request.getStatus()));
        }

        // Update request state to REJECTED (zero balance deduction)
        request.setStatus(LeaveRequestStatus.REJECTED);
        request.setReviewedBy(manager);
        request.setReviewedAt(LocalDateTime.now());
        if (managerComment != null && !managerComment.isBlank()) {
            request.setManagerComment(managerComment.trim());
        }

        LeaveRequest saved = leaveRequestRepository.save(request);

        // Transactional Audit Trail
        if (auditService != null) {
            auditService.recordEvent(
                    manager.getEmail(),
                    manager.getRole().name(),
                    AuditEventAction.REQUEST_REJECTED,
                    "LEAVE_REQUEST",
                    saved.getId(),
                    String.format("Rejected request #%d for %s. Reason: %s",
                            saved.getId(), saved.getEmployee().getFullName(),
                            managerComment != null && !managerComment.isBlank() ? managerComment : "No comment"));
        }

        // In-App Notification to Employee
        if (notificationService != null) {
            notificationService.sendNotification(
                    saved.getEmployee(),
                    "Leave Request Rejected",
                    String.format("Your %s request #%d was rejected by %s.",
                            saved.getLeaveType().getDisplayName(), saved.getId(), manager.getFullName()),
                    "/leave-requests/" + saved.getId());
        }

        return saved;
    }

    /**
     * Cancels a leave request (PENDING or APPROVED) according to documented policy.
     * Policy:
     * - PENDING requests can be cancelled by the owner anytime (0 balance
     * adjustment).
     * - APPROVED requests can be cancelled ONLY if startDate is in the future.
     * The deducted days are transactionally restored to the balance.
     */
    @Transactional
    public LeaveRequest cancelRequest(Long requestId, Long currentUserId, String reason, boolean isManager) {
        User actor = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + currentUserId));

        LeaveRequest request = leaveRequestRepository.findByIdWithDetails(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + requestId));

        // Ownership verification
        if (!isManager && !request.getEmployee().getId().equals(currentUserId)) {
            throw new AccessDeniedException("You are not authorized to cancel another employee's leave request.");
        }

        // Check terminal states
        if (request.getStatus() == LeaveRequestStatus.REJECTED) {
            throw new InvalidStateTransitionException("Cannot cancel a request that has already been rejected.");
        }
        if (request.getStatus() == LeaveRequestStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Request #" + requestId + " is already cancelled.");
        }

        // If APPROVED: enforce future-date cancellation policy and restore balance
        if (request.getStatus() == LeaveRequestStatus.APPROVED) {
            LocalDate today = LocalDate.now();
            if (!request.getStartDate().isAfter(today)) {
                throw new InvalidStateTransitionException(
                        "Cannot cancel approved leave that has already commenced or concluded (Start date: "
                                + request.getStartDate() + "). Please contact HR.");
            }

            // Restore balance
            LeaveBalance balance = leaveBalanceRepository.findWithLockByUserIdAndLeaveType(
                    request.getEmployee().getId(), request.getLeaveType())
                    .orElseThrow(() -> new ResourceNotFoundException("Leave balance record not found."));

            int oldUsed = balance.getUsedDays();
            balance.setUsedDays(Math.max(0, oldUsed - request.getDaysRequested()));
            LeaveBalance savedBalance = leaveBalanceRepository.save(balance);

            if (auditService != null) {
                auditService.recordEvent(
                        actor.getEmail(),
                        actor.getRole().name(),
                        AuditEventAction.BALANCE_ADJUSTED,
                        "LEAVE_BALANCE",
                        balance.getId(),
                        String.format("Restored %d days to %s balance due to request #%d cancellation. Used: %d -> %d",
                                request.getDaysRequested(), request.getLeaveType().getDisplayName(),
                                request.getId(), oldUsed, balance.getUsedDays()));
            }
        }

        // Transition to CANCELLED
        request.setStatus(LeaveRequestStatus.CANCELLED);
        request.setCancelledBy(actor);
        request.setCancelledAt(LocalDateTime.now());
        if (reason != null && !reason.isBlank()) {
            request.setCancellationReason(reason.trim());
        }

        LeaveRequest saved = leaveRequestRepository.save(request);

        // Transactional Audit Trail
        if (auditService != null) {
            auditService.recordEvent(
                    actor.getEmail(),
                    actor.getRole().name(),
                    AuditEventAction.REQUEST_CANCELLED,
                    "LEAVE_REQUEST",
                    saved.getId(),
                    String.format("Cancelled request #%d by %s. Reason: %s",
                            saved.getId(), actor.getFullName(),
                            reason != null && !reason.isBlank() ? reason : "Self-service cancellation"));
        }

        // Notify relevant party
        if (notificationService != null) {
            if (isManager) {
                notificationService.sendNotification(
                        saved.getEmployee(),
                        "Leave Request Cancelled by Manager",
                        String.format("Your leave request #%d was cancelled by manager %s.",
                                saved.getId(), actor.getFullName()),
                        "/leave-requests/" + saved.getId());
            } else {
                List<User> managers = userRepository.findByRole(Role.ROLE_MANAGER);
                for (User mgr : managers) {
                    notificationService.sendNotification(
                            mgr,
                            "Leave Request Cancelled by Employee",
                            String.format("%s cancelled request #%d (%s, %d days).",
                                    actor.getFullName(), saved.getId(),
                                    saved.getLeaveType().getDisplayName(), saved.getDaysRequested()),
                            "/leave-requests/" + saved.getId());
                }
            }
        }

        return saved;
    }

    /**
     * Search and filter leave requests with server-side pagination.
     */
    @Transactional(readOnly = true)
    public Page<LeaveRequest> searchRequests(LeaveRequestSearchCriteria criteria, Long employeeIdScope,
            Pageable pageable) {
        Specification<LeaveRequest> spec = LeaveRequestSpecifications.withCriteria(criteria, employeeIdScope);
        return leaveRequestRepository.findAll(spec, pageable);
    }

    /**
     * Retrieves all approved leave requests for a given calendar month and year.
     */
    @Transactional(readOnly = true)
    public List<LeaveRequest> getApprovedLeavesForMonth(int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDate monthStart = ym.atDay(1);
        LocalDate monthEnd = ym.atEndOfMonth();
        return leaveRequestRepository.findApprovedRequestsInDateRange(monthStart, monthEnd);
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
     * Retrieves leave requests for an employee with server-side pagination.
     */
    @Transactional(readOnly = true)
    public Page<LeaveRequest> getEmployeeRequestsPaged(Long employeeId, Pageable pageable) {
        return leaveRequestRepository.findByEmployeeIdPaged(employeeId, pageable);
    }

    /**
     * Retrieves all pending leave requests for the manager dashboard.
     */
    @Transactional(readOnly = true)
    public List<LeaveRequest> getPendingRequests() {
        return leaveRequestRepository.findByStatusWithDetails(LeaveRequestStatus.PENDING);
    }

    /**
     * Retrieves pending leave requests with pagination.
     */
    @Transactional(readOnly = true)
    public Page<LeaveRequest> getPendingRequestsPaged(Pageable pageable) {
        return leaveRequestRepository.findByStatusPaged(LeaveRequestStatus.PENDING, pageable);
    }

    /**
     * Fetches employee's current balance for a specific leave type.
     */
    @Transactional(readOnly = true)
    public LeaveBalance getEmployeeBalance(Long employeeId, com.example.leaveflow.entity.LeaveType leaveType) {
        return leaveBalanceRepository.findByUserIdAndLeaveType(employeeId, leaveType)
                .orElse(null);
    }

    /**
     * Finds overlapping approved leaves for teammates in the same department to
     * warn manager of staffing risk.
     */
    @Transactional(readOnly = true)
    public List<LeaveRequest> getTeamAbsenceConflicts(String department, LocalDate startDate, LocalDate endDate,
            Long excludeRequestId) {
        if (department == null || department.isBlank() || startDate == null || endDate == null) {
            return java.util.Collections.emptyList();
        }
        return leaveRequestRepository.findDepartmentAbsenceConflicts(department, startDate, endDate, excludeRequestId);
    }

    /**
     * Retrieves pending leave requests scoped to a manager's direct reports or
     * department.
     */
    @Transactional(readOnly = true)
    public List<LeaveRequest> getTeamPendingRequests(Long managerId, String department) {
        if (managerId == null && (department == null || department.isBlank())) {
            return getPendingRequests();
        }
        return leaveRequestRepository.findTeamPendingRequests(managerId, department, LeaveRequestStatus.PENDING);
    }

    /**
     * Retrieves all leave requests sorted by creation date descending.
     */
    @Transactional(readOnly = true)
    public List<LeaveRequest> getAllRequests() {
        return leaveRequestRepository.findAllWithDetails();
    }
}
