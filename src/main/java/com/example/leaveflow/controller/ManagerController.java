package com.example.leaveflow.controller;

import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.exception.InsufficientLeaveBalanceException;
import com.example.leaveflow.exception.InvalidStateTransitionException;
import com.example.leaveflow.exception.ResourceNotFoundException;
import com.example.leaveflow.security.CustomUserDetails;
import com.example.leaveflow.service.LeaveService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/manager")
public class ManagerController {

    private final LeaveService leaveService;
    private final com.example.leaveflow.service.UserService userService;

    public ManagerController(LeaveService leaveService, com.example.leaveflow.service.UserService userService) {
        this.leaveService = leaveService;
        this.userService = userService;
    }

    @RequestMapping(value = "/dashboard", method = {org.springframework.web.bind.annotation.RequestMethod.GET, org.springframework.web.bind.annotation.RequestMethod.POST})
    public String dashboard(@AuthenticationPrincipal CustomUserDetails userDetails,
                            org.springframework.security.core.Authentication authentication,
                            Model model) {
        if (userDetails != null) {
            model.addAttribute("user", userDetails);
        } else {
            com.example.leaveflow.entity.User user = userService.getByEmail(authentication.getName());
            model.addAttribute("user", user);
        }
        List<LeaveRequest> pendingRequests = leaveService.getPendingRequests();

        // Precompute current remaining balance for each pending request
        Map<Long, Integer> remainingBalances = new HashMap<>();
        for (LeaveRequest req : pendingRequests) {
            LeaveBalance balance = leaveService.getEmployeeBalance(req.getEmployee().getId(), req.getLeaveType());
            remainingBalances.put(req.getId(), balance != null ? balance.getRemainingDays() : 0);
        }

        model.addAttribute("user", userDetails);
        model.addAttribute("pendingRequests", pendingRequests);
        model.addAttribute("remainingBalances", remainingBalances);
        return "manager/dashboard";
    }

    @GetMapping("/requests/{id}/review")
    public String reviewRequest(@PathVariable("id") Long id,
                                @AuthenticationPrincipal CustomUserDetails userDetails,
                                Model model) {
        LeaveRequest request = leaveService.getRequestDetails(id, userDetails.getId(), true);
        LeaveBalance balance = leaveService.getEmployeeBalance(request.getEmployee().getId(), request.getLeaveType());

        model.addAttribute("user", userDetails);
        model.addAttribute("request", request);
        model.addAttribute("balance", balance);
        return "manager/request-review";
    }

    @PostMapping("/requests/{id}/approve")
    public String approveRequest(
            @PathVariable("id") Long id,
            @RequestParam(value = "managerComment", required = false) String managerComment,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            RedirectAttributes redirectAttributes) {

        try {
            LeaveRequest approved = leaveService.approveRequest(id, userDetails.getId(), managerComment);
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
            RedirectAttributes redirectAttributes) {

        try {
            LeaveRequest rejected = leaveService.rejectRequest(id, userDetails.getId(), managerComment);
            redirectAttributes.addFlashAttribute("successMessage", String.format(
                    "Leave request #%d for %s has been REJECTED. No leave balance was consumed.",
                    rejected.getId(), rejected.getEmployee().getFullName()
            ));
        } catch (InvalidStateTransitionException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/manager/dashboard";
    }
}
