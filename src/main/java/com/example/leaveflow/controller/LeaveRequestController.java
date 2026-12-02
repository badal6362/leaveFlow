package com.example.leaveflow.controller;

import com.example.leaveflow.dto.LeaveRequestForm;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.exception.InsufficientLeaveBalanceException;
import com.example.leaveflow.exception.InvalidLeaveRequestException;
import com.example.leaveflow.exception.InvalidStateTransitionException;
import com.example.leaveflow.exception.OverlappingLeaveRequestException;
import com.example.leaveflow.exception.ResourceNotFoundException;
import com.example.leaveflow.security.CustomUserDetails;
import com.example.leaveflow.service.LeaveService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/leave-requests")
public class LeaveRequestController {

    private final LeaveService leaveService;
    private final com.example.leaveflow.service.UserService userService;
    private final com.example.leaveflow.service.LeavePolicyService leavePolicyService;
    private final com.example.leaveflow.service.HolidayService holidayService;

    public LeaveRequestController(LeaveService leaveService,
            com.example.leaveflow.service.UserService userService,
            com.example.leaveflow.service.LeavePolicyService leavePolicyService,
            com.example.leaveflow.service.HolidayService holidayService) {
        this.leaveService = leaveService;
        this.userService = userService;
        this.leavePolicyService = leavePolicyService;
        this.holidayService = holidayService;
    }

    private void populateFormAttributes(Model model, Long employeeId, Object userObj) {
        model.addAttribute("user", userObj);
        model.addAttribute("leaveTypes", LeaveType.values());
        model.addAttribute("balances", leaveService.getEmployeeBalances(employeeId));
        model.addAttribute("policies", leavePolicyService.getActivePolicies());
        model.addAttribute("holidayDates", holidayService.getActiveHolidays().stream()
                .map(h -> h.getHolidayDate().toString())
                .toList());
    }

    @GetMapping("/new")
    public String showRequestForm(Model model,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            org.springframework.security.core.Authentication authentication) {
        Long employeeId = userDetails != null ? userDetails.getId()
                : userService.getByEmail(authentication.getName()).getId();
        if (!model.containsAttribute("leaveRequestForm")) {
            model.addAttribute("leaveRequestForm", new LeaveRequestForm());
        }
        Object userObj = userDetails != null ? userDetails : userService.getByEmail(authentication.getName());
        populateFormAttributes(model, employeeId, userObj);
        return "employee/request-form";
    }

    @PostMapping
    public String submitLeaveRequest(
            @Valid @ModelAttribute("leaveRequestForm") LeaveRequestForm form,
            BindingResult bindingResult,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            org.springframework.security.core.Authentication authentication,
            Model model,
            RedirectAttributes redirectAttributes) {

        Long employeeId = userDetails != null ? userDetails.getId()
                : userService.getByEmail(authentication.getName()).getId();

        // Additional date validation check before service invocation
        if (form.getStartDate() != null && form.getEndDate() != null
                && form.getStartDate().isAfter(form.getEndDate())) {
            bindingResult.rejectValue("endDate", "error.endDate", "End date cannot be earlier than start date.");
        }

        if (bindingResult.hasErrors()) {
            Object userObj = userDetails != null ? userDetails : userService.getByEmail(authentication.getName());
            populateFormAttributes(model, employeeId, userObj);
            return "employee/request-form";
        }

        try {
            leaveService.createLeaveRequest(employeeId, form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Your leave request has been submitted successfully and is awaiting manager review.");
            return "redirect:/employee/dashboard";
        } catch (InvalidLeaveRequestException | OverlappingLeaveRequestException
                | InsufficientLeaveBalanceException ex) {
            Object userObj = userDetails != null ? userDetails : userService.getByEmail(authentication.getName());
            populateFormAttributes(model, employeeId, userObj);
            model.addAttribute("errorMessage", ex.getMessage());
            return "employee/request-form";
        }
    }

    @GetMapping("/{id}")
    public String viewRequestDetails(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            org.springframework.security.core.Authentication authentication,
            Model model) {

        Long currentUserId = userDetails != null ? userDetails.getId()
                : userService.getByEmail(authentication.getName()).getId();
        boolean isManager = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_MANAGER") || a.getAuthority().equals("ROLE_ADMIN"));

        LeaveRequest request = leaveService.getRequestDetails(id, currentUserId, isManager);
        model.addAttribute("request", request);
        model.addAttribute("user",
                userDetails != null ? userDetails : userService.getByEmail(authentication.getName()));
        model.addAttribute("isManager", isManager);
        return "employee/request-details";
    }

    @PostMapping("/{id}/cancel")
    public String cancelLeaveRequest(
            @PathVariable("id") Long id,
            @RequestParam(value = "cancellationReason", required = false) String cancellationReason,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            org.springframework.security.core.Authentication authentication,
            RedirectAttributes redirectAttributes) {

        Long currentUserId = userDetails != null ? userDetails.getId()
                : userService.getByEmail(authentication.getName()).getId();
        boolean isManager = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_MANAGER") || a.getAuthority().equals("ROLE_ADMIN"));

        try {
            LeaveRequest cancelled = leaveService.cancelRequest(id, currentUserId, cancellationReason, isManager);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Leave request #" + cancelled.getId() + " has been successfully CANCELLED.");
        } catch (InvalidStateTransitionException | ResourceNotFoundException | IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return isManager ? "redirect:/manager/dashboard" : "redirect:/employee/dashboard";
    }
}
