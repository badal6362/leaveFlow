package com.example.leaveflow.controller;

import com.example.leaveflow.dto.LeaveRequestSearchCriteria;
import com.example.leaveflow.entity.AuditEvent;
import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeavePolicy;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveRequestStatus;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.exception.InsufficientLeaveBalanceException;
import com.example.leaveflow.exception.InvalidStateTransitionException;
import com.example.leaveflow.exception.ResourceNotFoundException;
import com.example.leaveflow.security.CustomUserDetails;
import com.example.leaveflow.service.AuditService;
import com.example.leaveflow.service.LeavePolicyService;
import com.example.leaveflow.service.LeaveService;
import com.example.leaveflow.service.UserService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/manager")
public class ManagerController {

    private final LeaveService leaveService;
    private final UserService userService;
    private final AuditService auditService;
    private final LeavePolicyService leavePolicyService;

    public ManagerController(LeaveService leaveService,
                             UserService userService,
                             AuditService auditService,
                             LeavePolicyService leavePolicyService) {
        this.leaveService = leaveService;
        this.userService = userService;
        this.auditService = auditService;
        this.leavePolicyService = leavePolicyService;
    }

    private Long resolveUserId(CustomUserDetails userDetails, Authentication authentication) {
        if (userDetails != null) {
            return userDetails.getId();
        }
        return userService.getByEmail(authentication.getName()).getId();
    }

    private Object resolveUserPrincipal(CustomUserDetails userDetails, Authentication authentication) {
        return userDetails != null ? userDetails : userService.getByEmail(authentication.getName());
    }

    @RequestMapping(value = "/dashboard", method = {org.springframework.web.bind.annotation.RequestMethod.GET, org.springframework.web.bind.annotation.RequestMethod.POST})
    public String dashboard(@AuthenticationPrincipal CustomUserDetails userDetails,
                            Authentication authentication,
                            Model model) {
        Object principal = resolveUserPrincipal(userDetails, authentication);
        model.addAttribute("user", principal);

        List<LeaveRequest> pendingRequests = leaveService.getPendingRequests();

        // Precompute current remaining balance for each pending request
        Map<Long, Integer> remainingBalances = new HashMap<>();
        for (LeaveRequest req : pendingRequests) {
            LeaveBalance balance = leaveService.getEmployeeBalance(req.getEmployee().getId(), req.getLeaveType());
            remainingBalances.put(req.getId(), balance != null ? balance.getRemainingDays() : 0);
        }

        model.addAttribute("pendingRequests", pendingRequests);
        model.addAttribute("remainingBalances", remainingBalances);
        return "manager/dashboard";
    }

    @GetMapping("/requests")
    public String viewAllRequests(
            @ModelAttribute("criteria") LeaveRequestSearchCriteria criteria,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication,
            Model model) {

        model.addAttribute("user", resolveUserPrincipal(userDetails, authentication));

        Pageable pageable = PageRequest.of(Math.max(0, page), size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<LeaveRequest> requestPage = leaveService.searchRequests(criteria, null, pageable);

        model.addAttribute("requestPage", requestPage);
        model.addAttribute("criteria", criteria);
        model.addAttribute("leaveTypes", LeaveType.values());
        model.addAttribute("statuses", LeaveRequestStatus.values());
        return "manager/all-requests";
    }

    @GetMapping("/requests/{id}/review")
    public String reviewRequest(@PathVariable("id") Long id,
                                @AuthenticationPrincipal CustomUserDetails userDetails,
                                Authentication authentication,
                                Model model) {
        Long managerId = resolveUserId(userDetails, authentication);
        LeaveRequest request = leaveService.getRequestDetails(id, managerId, true);
        LeaveBalance balance = leaveService.getEmployeeBalance(request.getEmployee().getId(), request.getLeaveType());

        List<LeaveRequest> teamConflicts = java.util.Collections.emptyList();
        if (request.getEmployee() != null && request.getEmployee().getDepartment() != null) {
            teamConflicts = leaveService.getTeamAbsenceConflicts(
                    request.getEmployee().getDepartment(),
                    request.getStartDate(),
                    request.getEndDate(),
                    request.getId()
            );
        }

        model.addAttribute("user", resolveUserPrincipal(userDetails, authentication));
        model.addAttribute("request", request);
        model.addAttribute("balance", balance);
        model.addAttribute("teamConflicts", teamConflicts);
        return "manager/request-review";
    }

    @PostMapping("/requests/{id}/approve")
    public String approveRequest(
            @PathVariable("id") Long id,
            @RequestParam(value = "managerComment", required = false) String managerComment,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        Long managerId = resolveUserId(userDetails, authentication);
        try {
            LeaveRequest approved = leaveService.approveRequest(id, managerId, managerComment);
            redirectAttributes.addFlashAttribute("successMessage", String.format(
                    "Leave request #%d for %s (%d days) has been APPROVED successfully. Balance has been deducted.",
                    approved.getId(), approved.getEmployee().getFullName(), approved.getDaysRequested()
            ));
        } catch (InsufficientLeaveBalanceException | InvalidStateTransitionException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/manager/dashboard";
    }

    @PostMapping("/requests/{id}/reject")
    public String rejectRequest(
            @PathVariable("id") Long id,
            @RequestParam(value = "managerComment", required = false) String managerComment,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        Long managerId = resolveUserId(userDetails, authentication);
        try {
            LeaveRequest rejected = leaveService.rejectRequest(id, managerId, managerComment);
            redirectAttributes.addFlashAttribute("successMessage", String.format(
                    "Leave request #%d for %s has been REJECTED. No leave balance was consumed.",
                    rejected.getId(), rejected.getEmployee().getFullName()
            ));
        } catch (InvalidStateTransitionException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/manager/dashboard";
    }

    @GetMapping("/audit-logs")
    public String viewAuditLogs(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "15") int size,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication,
            Model model) {

        model.addAttribute("user", resolveUserPrincipal(userDetails, authentication));
        Pageable pageable = PageRequest.of(Math.max(0, page), size, Sort.by(Sort.Direction.DESC, "timestamp"));
        Page<AuditEvent> auditPage = auditService.getAuditTrail(pageable);

        model.addAttribute("auditPage", auditPage);
        return "manager/audit-logs";
    }

    @GetMapping("/policies")
    public String viewPolicies(@AuthenticationPrincipal CustomUserDetails userDetails,
                               Authentication authentication,
                               Model model) {
        model.addAttribute("user", resolveUserPrincipal(userDetails, authentication));
        List<LeavePolicy> policies = leavePolicyService.getAllPolicies();
        model.addAttribute("policies", policies);
        return "manager/policies";
    }

    @PostMapping("/policies/{leaveType}")
    public String updatePolicy(
            @PathVariable("leaveType") LeaveType leaveType,
            @RequestParam("defaultAllocatedDays") Integer defaultAllocatedDays,
            @RequestParam(value = "excludeWeekends", defaultValue = "false") boolean excludeWeekends,
            @RequestParam(value = "excludeHolidays", defaultValue = "false") boolean excludeHolidays,
            @RequestParam(value = "maxConsecutiveDays", required = false) Integer maxConsecutiveDays,
            @RequestParam("description") String description,
            @RequestParam(value = "active", defaultValue = "false") boolean active,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        String actorEmail = (userDetails != null) ? userDetails.getUsername() : authentication.getName();
        String actorRole = (userDetails != null && userDetails.getRole() != null) ? userDetails.getRole().name() : "ROLE_MANAGER";

        try {
            leavePolicyService.updatePolicy(
                    leaveType,
                    defaultAllocatedDays,
                    excludeWeekends,
                    excludeHolidays,
                    maxConsecutiveDays,
                    description,
                    active,
                    actorEmail,
                    actorRole
            );
            redirectAttributes.addFlashAttribute("successMessage",
                    "Leave policy for " + leaveType.getDisplayName() + " has been updated successfully.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/manager/policies";
    }
}
