package com.example.leaveflow.service;

import com.example.leaveflow.entity.AuditEventAction;
import com.example.leaveflow.entity.LeavePolicy;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.exception.ResourceNotFoundException;
import com.example.leaveflow.repository.LeavePolicyRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeavePolicyService {

    private static final Logger log = LoggerFactory.getLogger(LeavePolicyService.class);

    private final LeavePolicyRepository leavePolicyRepository;
    private final AuditService auditService;

    public LeavePolicyService(LeavePolicyRepository leavePolicyRepository, AuditService auditService) {
        this.leavePolicyRepository = leavePolicyRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<LeavePolicy> getAllPolicies() {
        return leavePolicyRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<LeavePolicy> getActivePolicies() {
        return leavePolicyRepository.findByActiveTrue();
    }

    @Transactional(readOnly = true)
    public LeavePolicy getPolicy(LeaveType leaveType) {
        return leavePolicyRepository.findByLeaveType(leaveType)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not configured for: " + leaveType));
    }

    @Transactional
    public LeavePolicy updatePolicy(LeaveType leaveType, Integer defaultDays, boolean excludeWeekends,
                                    Integer maxConsecutiveDays, String description, boolean active,
                                    String actorEmail, String actorRole) {
        LeavePolicy policy = leavePolicyRepository.findByLeaveType(leaveType)
                .orElseGet(() -> new LeavePolicy(leaveType, defaultDays, excludeWeekends, maxConsecutiveDays, description, active));

        policy.setDefaultAllocatedDays(defaultDays);
        policy.setExcludeWeekends(excludeWeekends);
        policy.setMaxConsecutiveDays(maxConsecutiveDays);
        policy.setDescription(description);
        policy.setActive(active);

        LeavePolicy saved = leavePolicyRepository.save(policy);

        auditService.recordEvent(
                actorEmail,
                actorRole,
                AuditEventAction.POLICY_UPDATED,
                "LEAVE_POLICY",
                saved.getId(),
                String.format("Updated policy for %s: allocatedDays=%d, excludeWeekends=%b, active=%b",
                        leaveType, defaultDays, excludeWeekends, active)
        );

        log.info("Policy updated for {}: allocatedDays={}, excludeWeekends={}", leaveType, defaultDays, excludeWeekends);
        return saved;
    }
}
