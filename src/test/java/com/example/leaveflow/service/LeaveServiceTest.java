package com.example.leaveflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.leaveflow.dto.LeaveRequestForm;
import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveRequestStatus;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.exception.InsufficientLeaveBalanceException;
import com.example.leaveflow.exception.InvalidStateTransitionException;
import com.example.leaveflow.exception.OverlappingLeaveRequestException;
import com.example.leaveflow.repository.LeaveBalanceRepository;
import com.example.leaveflow.repository.LeaveRequestRepository;
import com.example.leaveflow.repository.UserRepository;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class LeaveServiceTest {

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Mock
    private LeaveBalanceRepository leaveBalanceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private LeaveCalculationService leaveCalculationService;

    @Mock
    private AuditService auditService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private com.example.leaveflow.repository.LeavePolicyRepository leavePolicyRepository;

    @InjectMocks
    private LeaveService leaveService;

    private User employee;
    private User manager;
    private LeaveBalance annualBalance;

    @BeforeEach
    void setUp() {
        employee = new User("Sarah Connor", "employee@leaveflow.com", "hash", Role.ROLE_EMPLOYEE, true);
        employee.setId(10L);

        manager = new User("Alex Vance", "manager@leaveflow.com", "hash", Role.ROLE_MANAGER, true);
        manager.setId(99L);

        annualBalance = new LeaveBalance(employee, LeaveType.ANNUAL, 20, 2); // 18 remaining
        annualBalance.setId(100L);
    }

    @Test
    @DisplayName("Successfully create leave request when valid data provided")
    void testCreateLeaveRequestSuccess() {
        LocalDate start = LocalDate.of(2026, 11, 2);
        LocalDate end = LocalDate.of(2026, 11, 4);
        LeaveRequestForm form = new LeaveRequestForm(LeaveType.ANNUAL, start, end, "Doctor appointment");

        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(leaveCalculationService.calculateDays(eq(start), eq(end), anyBoolean())).thenReturn(3);
        when(leaveRequestRepository.findOverlappingRequests(eq(10L), eq(start), eq(end), any()))
                .thenReturn(Collections.emptyList());
        when(leaveBalanceRepository.findByUserIdAndLeaveType(10L, LeaveType.ANNUAL))
                .thenReturn(Optional.of(annualBalance));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LeaveRequest created = leaveService.createLeaveRequest(10L, form);

        assertNotNull(created);
        assertEquals(LeaveRequestStatus.PENDING, created.getStatus());
        assertEquals(3, created.getDaysRequested());
        assertEquals(employee, created.getEmployee());
        assertEquals(LeaveType.ANNUAL, created.getLeaveType());
        verify(leaveRequestRepository, times(1)).save(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("Reject leave request creation when dates overlap with existing request")
    void testCreateLeaveRequestOverlappingClash() {
        LocalDate start = LocalDate.of(2026, 11, 2);
        LocalDate end = LocalDate.of(2026, 11, 4);
        LeaveRequestForm form = new LeaveRequestForm(LeaveType.ANNUAL, start, end, "Personal work");

        LeaveRequest existing = new LeaveRequest(employee, LeaveType.ANNUAL, start, end, 3, "Existing leave");
        existing.setStatus(LeaveRequestStatus.PENDING);

        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(leaveCalculationService.calculateDays(eq(start), eq(end), anyBoolean())).thenReturn(3);
        when(leaveRequestRepository.findOverlappingRequests(eq(10L), eq(start), eq(end), any()))
                .thenReturn(List.of(existing));

        assertThrows(OverlappingLeaveRequestException.class, () -> leaveService.createLeaveRequest(10L, form));
        verify(leaveRequestRepository, never()).save(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("Enforce policy rules when leave policy excludes weekends")
    void testCreateLeaveRequestWithPolicyExcludingWeekends() {
        LocalDate start = LocalDate.of(2026, 11, 6); // Friday
        LocalDate end = LocalDate.of(2026, 11, 9);   // Monday
        LeaveRequestForm form = new LeaveRequestForm(LeaveType.ANNUAL, start, end, "Extended weekend trip");

        com.example.leaveflow.entity.LeavePolicy policy = new com.example.leaveflow.entity.LeavePolicy(
                LeaveType.ANNUAL, 20, true, 10, "Excludes weekends", true);

        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(leavePolicyRepository.findByLeaveType(LeaveType.ANNUAL)).thenReturn(Optional.of(policy));
        when(leaveCalculationService.calculateDays(start, end, true)).thenReturn(2); // Friday and Monday only
        when(leaveRequestRepository.findOverlappingRequests(eq(10L), eq(start), eq(end), any()))
                .thenReturn(Collections.emptyList());
        when(leaveBalanceRepository.findByUserIdAndLeaveType(10L, LeaveType.ANNUAL))
                .thenReturn(Optional.of(annualBalance));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LeaveRequest created = leaveService.createLeaveRequest(10L, form);

        assertNotNull(created);
        assertEquals(2, created.getDaysRequested());
        verify(leaveCalculationService).calculateDays(start, end, true);
    }

    @Test
    @DisplayName("Reject leave request when requested duration exceeds policy max consecutive days limit")
    void testCreateLeaveRequestExceedingPolicyMaxConsecutiveDaysFails() {
        LocalDate start = LocalDate.of(2026, 11, 1);
        LocalDate end = LocalDate.of(2026, 11, 20); // 20 days
        LeaveRequestForm form = new LeaveRequestForm(LeaveType.ANNUAL, start, end, "Very long break");

        com.example.leaveflow.entity.LeavePolicy policy = new com.example.leaveflow.entity.LeavePolicy(
                LeaveType.ANNUAL, 20, false, 14, "Max 14 consecutive days", true);

        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(leavePolicyRepository.findByLeaveType(LeaveType.ANNUAL)).thenReturn(Optional.of(policy));
        when(leaveCalculationService.calculateDays(start, end, false)).thenReturn(20);

        com.example.leaveflow.exception.InvalidLeaveRequestException ex = assertThrows(
                com.example.leaveflow.exception.InvalidLeaveRequestException.class,
                () -> leaveService.createLeaveRequest(10L, form)
        );

        org.junit.jupiter.api.Assertions.assertTrue(ex.getMessage().contains("exceeds maximum policy limit of 14 consecutive days"));
        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    @DisplayName("Successfully approve leave request and deduct balance transactionally")
    void testApproveRequestSuccess() {
        LeaveRequest request = new LeaveRequest(employee, LeaveType.ANNUAL,
                LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4), 3, "Vacation");
        request.setId(50L);
        request.setStatus(LeaveRequestStatus.PENDING);

        when(userRepository.findById(99L)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.findByIdWithDetails(50L)).thenReturn(Optional.of(request));
        when(leaveBalanceRepository.findWithLockByUserIdAndLeaveType(10L, LeaveType.ANNUAL))
                .thenReturn(Optional.of(annualBalance)); // 2 used out of 20
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequest approved = leaveService.approveRequest(50L, 99L, "Approved, enjoy!");

        assertEquals(LeaveRequestStatus.APPROVED, approved.getStatus());
        assertEquals(manager, approved.getReviewedBy());
        assertNotNull(approved.getReviewedAt());
        assertEquals("Approved, enjoy!", approved.getManagerComment());

        // Initial used was 2, + 3 days requested = 5 used
        assertEquals(5, annualBalance.getUsedDays());
        assertEquals(15, annualBalance.getRemainingDays());

        verify(leaveBalanceRepository, times(1)).save(annualBalance);
        verify(leaveRequestRepository, times(1)).save(request);
        verify(notificationService, times(1)).sendNotification(
                eq(employee),
                eq("Leave Request Approved"),
                any(),
                eq("/leave-requests/50")
        );
    }

    @Test
    @DisplayName("Fail approval when employee has insufficient balance")
    void testApproveRequestInsufficientBalance() {
        // Request 25 days when balance only has 18 remaining
        LeaveRequest request = new LeaveRequest(employee, LeaveType.ANNUAL,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 25), 25, "Long leave");
        request.setId(51L);
        request.setStatus(LeaveRequestStatus.PENDING);

        when(userRepository.findById(99L)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.findByIdWithDetails(51L)).thenReturn(Optional.of(request));
        when(leaveBalanceRepository.findWithLockByUserIdAndLeaveType(10L, LeaveType.ANNUAL))
                .thenReturn(Optional.of(annualBalance)); // remaining is 18

        assertThrows(InsufficientLeaveBalanceException.class, () -> leaveService.approveRequest(51L, 99L, ""));
        // Ensure balance was NOT modified
        assertEquals(2, annualBalance.getUsedDays());
        verify(leaveBalanceRepository, never()).save(any());
    }

    @Test
    @DisplayName("Reject duplicate approval on already approved or rejected request")
    void testDuplicateApprovalThrowsInvalidStateTransition() {
        LeaveRequest request = new LeaveRequest(employee, LeaveType.ANNUAL,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 2), 2, "Trip");
        request.setId(52L);
        request.setStatus(LeaveRequestStatus.APPROVED); // already approved

        when(userRepository.findById(99L)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.findByIdWithDetails(52L)).thenReturn(Optional.of(request));

        assertThrows(InvalidStateTransitionException.class, () -> leaveService.approveRequest(52L, 99L, "Again"));
    }

    @Test
    @DisplayName("Successfully reject request without modifying leave balance")
    void testRejectRequestSuccess() {
        LeaveRequest request = new LeaveRequest(employee, LeaveType.ANNUAL,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 2), 2, "Conference");
        request.setId(53L);
        request.setStatus(LeaveRequestStatus.PENDING);

        when(userRepository.findById(99L)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.findByIdWithDetails(53L)).thenReturn(Optional.of(request));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequest rejected = leaveService.rejectRequest(53L, 99L, "Team coverage too low");

        assertEquals(LeaveRequestStatus.REJECTED, rejected.getStatus());
        assertEquals("Team coverage too low", rejected.getManagerComment());
        assertEquals(manager, rejected.getReviewedBy());

        // Balance must NEVER be modified or saved
        assertEquals(2, annualBalance.getUsedDays());
        verify(leaveBalanceRepository, never()).save(any());
        verify(leaveRequestRepository, times(1)).save(request);
    }

    @Test
    @DisplayName("Prevent non-manager employee from viewing another employee's request")
    void testEmployeeOwnershipRestriction() {
        User otherEmployee = new User("Other User", "other@leaveflow.com", "hash", Role.ROLE_EMPLOYEE, true);
        otherEmployee.setId(88L);

        LeaveRequest request = new LeaveRequest(otherEmployee, LeaveType.ANNUAL,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 2), 2, "Other's leave");
        request.setId(60L);

        when(leaveRequestRepository.findByIdWithDetails(60L)).thenReturn(Optional.of(request));

        // Employee Sarah (ID 10) tries to view Other's request (ID 88) as non-manager
        assertThrows(AccessDeniedException.class, () -> leaveService.getRequestDetails(60L, 10L, false));
    }

    @Test
    @DisplayName("Allow manager to view any employee's request")
    void testManagerCanViewAnyRequest() {
        LeaveRequest request = new LeaveRequest(employee, LeaveType.ANNUAL,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 2), 2, "Leave");
        request.setId(61L);

        when(leaveRequestRepository.findByIdWithDetails(61L)).thenReturn(Optional.of(request));

        LeaveRequest found = leaveService.getRequestDetails(61L, 99L, true);
        assertNotNull(found);
        assertEquals(request.getId(), found.getId());
    }

    @Test
    @DisplayName("Cancel PENDING leave request successfully with 0 balance deduction")
    void testCancelPendingRequestSuccess() {
        LeaveRequest request = new LeaveRequest(employee, LeaveType.ANNUAL,
                LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 3, "Trip");
        request.setId(70L);
        request.setStatus(LeaveRequestStatus.PENDING);

        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(leaveRequestRepository.findByIdWithDetails(70L)).thenReturn(Optional.of(request));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequest cancelled = leaveService.cancelRequest(70L, 10L, "Change of plans", false);

        assertEquals(LeaveRequestStatus.CANCELLED, cancelled.getStatus());
        assertEquals("Change of plans", cancelled.getCancellationReason());
        assertEquals(employee, cancelled.getCancelledBy());
        assertNotNull(cancelled.getCancelledAt());
        verify(leaveBalanceRepository, never()).save(any());
    }

    @Test
    @DisplayName("Cancel APPROVED request in future successfully restores balance")
    void testCancelApprovedFutureRequestRestoresBalance() {
        LeaveRequest request = new LeaveRequest(employee, LeaveType.ANNUAL,
                LocalDate.now().plusDays(10), LocalDate.now().plusDays(12), 3, "Conference");
        request.setId(71L);
        request.setStatus(LeaveRequestStatus.APPROVED);

        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(leaveRequestRepository.findByIdWithDetails(71L)).thenReturn(Optional.of(request));
        when(leaveBalanceRepository.findWithLockByUserIdAndLeaveType(10L, LeaveType.ANNUAL))
                .thenReturn(Optional.of(annualBalance)); // used = 2
        when(leaveBalanceRepository.save(any(LeaveBalance.class))).thenAnswer(i -> i.getArgument(0));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequest cancelled = leaveService.cancelRequest(71L, 10L, "Cancelled by user", false);

        assertEquals(LeaveRequestStatus.CANCELLED, cancelled.getStatus());
        assertEquals(0, annualBalance.getUsedDays()); // 2 - 3 capped at 0
        verify(leaveBalanceRepository, times(1)).save(annualBalance);
    }

    @Test
    @DisplayName("Reject cancellation of APPROVED request if already commenced or in past")
    void testCancelApprovedPastRequestFails() {
        LeaveRequest request = new LeaveRequest(employee, LeaveType.ANNUAL,
                LocalDate.now().minusDays(2), LocalDate.now().plusDays(1), 4, "Past trip");
        request.setId(72L);
        request.setStatus(LeaveRequestStatus.APPROVED);

        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(leaveRequestRepository.findByIdWithDetails(72L)).thenReturn(Optional.of(request));

        assertThrows(InvalidStateTransitionException.class,
                () -> leaveService.cancelRequest(72L, 10L, "Too late", false));
    }

    @Test
    @DisplayName("Reject cancellation if request is already cancelled or rejected")
    void testCancelTerminalRequestFails() {
        LeaveRequest cancelledReq = new LeaveRequest(employee, LeaveType.ANNUAL,
                LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 3, "Trip");
        cancelledReq.setId(73L);
        cancelledReq.setStatus(LeaveRequestStatus.CANCELLED);

        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(leaveRequestRepository.findByIdWithDetails(73L)).thenReturn(Optional.of(cancelledReq));

        assertThrows(InvalidStateTransitionException.class,
                () -> leaveService.cancelRequest(73L, 10L, "Cancel again", false));
    }
}
