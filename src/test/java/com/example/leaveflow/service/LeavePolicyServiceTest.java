package com.example.leaveflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.leaveflow.entity.AuditEventAction;
import com.example.leaveflow.entity.LeavePolicy;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.exception.ResourceNotFoundException;
import com.example.leaveflow.repository.LeavePolicyRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LeavePolicyServiceTest {

    @Mock
    private LeavePolicyRepository leavePolicyRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private LeavePolicyService leavePolicyService;

    private LeavePolicy annualPolicy;

    @BeforeEach
    void setUp() {
        annualPolicy = new LeavePolicy(LeaveType.ANNUAL, 20, false, 14, "Standard annual leave", true);
        annualPolicy.setId(1L);
    }

    @Test
    @DisplayName("Should return all configured leave policies")
    void testGetAllPolicies() {
        when(leavePolicyRepository.findAll()).thenReturn(List.of(annualPolicy));

        List<LeavePolicy> policies = leavePolicyService.getAllPolicies();
        assertEquals(1, policies.size());
        assertEquals(LeaveType.ANNUAL, policies.get(0).getLeaveType());
    }

    @Test
    @DisplayName("Should return only active policies")
    void testGetActivePolicies() {
        when(leavePolicyRepository.findByActiveTrue()).thenReturn(List.of(annualPolicy));

        List<LeavePolicy> active = leavePolicyService.getActivePolicies();
        assertEquals(1, active.size());
        assertTrue(active.get(0).isActive());
    }

    @Test
    @DisplayName("Should return policy by leave type when found")
    void testGetPolicyFound() {
        when(leavePolicyRepository.findByLeaveType(LeaveType.ANNUAL)).thenReturn(Optional.of(annualPolicy));

        LeavePolicy policy = leavePolicyService.getPolicy(LeaveType.ANNUAL);
        assertNotNull(policy);
        assertEquals(20, policy.getDefaultAllocatedDays());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when policy not found")
    void testGetPolicyNotFoundThrows() {
        when(leavePolicyRepository.findByLeaveType(LeaveType.SICK)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> leavePolicyService.getPolicy(LeaveType.SICK));
    }

    @Test
    @DisplayName("Should update existing policy, persist changes, and record audit event")
    void testUpdatePolicySuccess() {
        when(leavePolicyRepository.findByLeaveType(LeaveType.ANNUAL)).thenReturn(Optional.of(annualPolicy));
        when(leavePolicyRepository.save(any(LeavePolicy.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LeavePolicy updated = leavePolicyService.updatePolicy(
                LeaveType.ANNUAL,
                25,
                true,
                20,
                "Updated Annual Policy with weekend exclusion",
                true,
                "manager@leaveflow.com",
                "ROLE_MANAGER"
        );

        assertNotNull(updated);
        assertEquals(25, updated.getDefaultAllocatedDays());
        assertTrue(updated.isExcludeWeekends());
        assertEquals(20, updated.getMaxConsecutiveDays());

        verify(leavePolicyRepository, times(1)).save(annualPolicy);
        verify(auditService, times(1)).recordEvent(
                eq("manager@leaveflow.com"),
                eq("ROLE_MANAGER"),
                eq(AuditEventAction.POLICY_UPDATED),
                eq("LEAVE_POLICY"),
                eq(1L),
                any()
        );
    }
}
