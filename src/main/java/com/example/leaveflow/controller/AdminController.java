package com.example.leaveflow.controller;

import com.example.leaveflow.dto.LeaveRequestSearchCriteria;
import com.example.leaveflow.entity.Holiday;
import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeavePolicy;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.repository.UserSpecifications;
import com.example.leaveflow.security.CustomUserDetails;
import com.example.leaveflow.service.HolidayService;
import com.example.leaveflow.service.LeavePolicyService;
import com.example.leaveflow.service.LeaveService;
import com.example.leaveflow.service.ReportService;
import com.example.leaveflow.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final UserService userService;
    private final LeaveService leaveService;
    private final LeavePolicyService leavePolicyService;
    private final HolidayService holidayService;
    private final ReportService reportService;

    public AdminController(UserService userService,
                           LeaveService leaveService,
                           LeavePolicyService leavePolicyService,
                           HolidayService holidayService,
                           ReportService reportService) {
        this.userService = userService;
        this.leaveService = leaveService;
        this.leavePolicyService = leavePolicyService;
        this.holidayService = holidayService;
        this.reportService = reportService;
    }

    private User resolveUser(CustomUserDetails userDetails, Authentication authentication) {
        if (userDetails != null) {
            return userService.getById(userDetails.getId());
        }
        return userService.getByEmail(authentication.getName());
    }

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal CustomUserDetails userDetails,
                            Authentication authentication,
                            Model model) {
        User user = resolveUser(userDetails, authentication);
        model.addAttribute("user", user);

        Map<String, Long> statusCounts = reportService.getRequestCountsByStatus();
        model.addAttribute("statusCounts", statusCounts);
        model.addAttribute("totalUsers", userService.getAllUsers().size());
        model.addAttribute("activeUsers", userService.getAllUsers().stream().filter(User::isActive).count());
        model.addAttribute("upcomingHolidays", holidayService.getUpcomingHolidays());
        model.addAttribute("activeLeavesToday", reportService.getActiveAbsencesToday());
        model.addAttribute("recentPendingRequests", leaveService.getPendingRequests());

        return "admin/dashboard";
    }

    // --- Employee Management ---

    @GetMapping("/employees")
    public String listEmployees(@RequestParam(value = "keyword", required = false) String keyword,
                                @RequestParam(value = "department", required = false) String department,
                                @RequestParam(value = "role", required = false) Role role,
                                @RequestParam(value = "active", required = false) Boolean active,
                                @RequestParam(value = "page", defaultValue = "0") int page,
                                @RequestParam(value = "size", defaultValue = "10") int size,
                                @AuthenticationPrincipal CustomUserDetails userDetails,
                                Authentication authentication,
                                Model model) {
        model.addAttribute("user", resolveUser(userDetails, authentication));

        Pageable pageable = PageRequest.of(Math.max(0, page), size, Sort.by(Sort.Direction.ASC, "fullName"));
        Page<User> employeesPage = userService.findUsersPaged(
                UserSpecifications.withFilters(keyword, department, role, active), pageable);

        model.addAttribute("employeesPage", employeesPage);
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedDepartment", department);
        model.addAttribute("selectedRole", role);
        model.addAttribute("selectedActive", active);
        model.addAttribute("departments", userService.getDistinctDepartments());
        model.addAttribute("roles", Role.values());

        return "admin/employees";
    }

    @GetMapping("/employees/new")
    public String newEmployeeForm(@AuthenticationPrincipal CustomUserDetails userDetails,
                                  Authentication authentication,
                                  Model model) {
        model.addAttribute("user", resolveUser(userDetails, authentication));
        model.addAttribute("employee", new User());
        model.addAttribute("managers", userService.getManagers());
        model.addAttribute("departments", userService.getDistinctDepartments());
        model.addAttribute("roles", Role.values());
        return "admin/employee-form";
    }

    @PostMapping("/employees")
    public String createEmployee(@RequestParam("fullName") String fullName,
                                 @RequestParam("email") String email,
                                 @RequestParam("password") String password,
                                 @RequestParam(value = "employeeCode", required = false) String employeeCode,
                                 @RequestParam(value = "department", required = false) String department,
                                 @RequestParam(value = "jobTitle", required = false) String jobTitle,
                                 @RequestParam(value = "phone", required = false) String phone,
                                 @RequestParam(value = "managerId", required = false) Long managerId,
                                 @RequestParam("role") Role role,
                                 RedirectAttributes redirectAttributes) {
        try {
            userService.createUser(employeeCode, fullName, email, password, department, jobTitle, phone, managerId, role);
            redirectAttributes.addFlashAttribute("successMessage", "Employee " + fullName + " created successfully.");
            return "redirect:/admin/employees";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/admin/employees/new";
        }
    }

    @GetMapping("/employees/{id}/edit")
    public String editEmployeeForm(@PathVariable("id") Long id,
                                   @AuthenticationPrincipal CustomUserDetails userDetails,
                                   Authentication authentication,
                                   Model model) {
        model.addAttribute("user", resolveUser(userDetails, authentication));
        User target = userService.getById(id);
        model.addAttribute("employee", target);
        model.addAttribute("managers", userService.getManagers());
        model.addAttribute("departments", userService.getDistinctDepartments());
        model.addAttribute("roles", Role.values());
        return "admin/employee-form";
    }

    @PostMapping("/employees/{id}/edit")
    public String updateEmployee(@PathVariable("id") Long id,
                                 @RequestParam("fullName") String fullName,
                                 @RequestParam("email") String email,
                                 @RequestParam(value = "department", required = false) String department,
                                 @RequestParam(value = "jobTitle", required = false) String jobTitle,
                                 @RequestParam(value = "phone", required = false) String phone,
                                 @RequestParam(value = "managerId", required = false) Long managerId,
                                 @RequestParam("role") Role role,
                                 @RequestParam(value = "active", defaultValue = "false") boolean active,
                                 RedirectAttributes redirectAttributes) {
        try {
            userService.updateUser(id, fullName, email, department, jobTitle, phone, managerId, role, active);
            redirectAttributes.addFlashAttribute("successMessage", "Employee record updated successfully.");
            return "redirect:/admin/employees";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/admin/employees/" + id + "/edit";
        }
    }

    @PostMapping("/employees/{id}/toggle-status")
    public String toggleEmployeeStatus(@PathVariable("id") Long id,
                                       @AuthenticationPrincipal CustomUserDetails userDetails,
                                       Authentication authentication,
                                       RedirectAttributes redirectAttributes) {
        User admin = resolveUser(userDetails, authentication);
        userService.toggleUserStatus(id, admin.getEmail());
        redirectAttributes.addFlashAttribute("successMessage", "Account status updated successfully.");
        return "redirect:/admin/employees";
    }

    @GetMapping("/employees/{id}/balances")
    public String viewEmployeeBalances(@PathVariable("id") Long id,
                                       @AuthenticationPrincipal CustomUserDetails userDetails,
                                       Authentication authentication,
                                       Model model) {
        model.addAttribute("user", resolveUser(userDetails, authentication));
        User target = userService.getById(id);
        model.addAttribute("targetEmployee", target);
        model.addAttribute("balances", userService.getUserBalances(id));
        model.addAttribute("leaveTypes", LeaveType.values());
        return "admin/employee-balances";
    }

    @PostMapping("/employees/{id}/balances")
    public String adjustEmployeeBalance(@PathVariable("id") Long id,
                                        @RequestParam("leaveType") LeaveType leaveType,
                                        @RequestParam("allocatedDays") int allocatedDays,
                                        @RequestParam("usedDays") int usedDays,
                                        @RequestParam("reason") String reason,
                                        @AuthenticationPrincipal CustomUserDetails userDetails,
                                        Authentication authentication,
                                        RedirectAttributes redirectAttributes) {
        User admin = resolveUser(userDetails, authentication);
        try {
            userService.adjustUserBalance(id, leaveType, allocatedDays, usedDays, reason, admin.getEmail());
            redirectAttributes.addFlashAttribute("successMessage", "Leave balance adjusted successfully.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/employees/" + id + "/balances";
    }

    // --- Leave Policies ---

    @GetMapping("/policies")
    public String viewPolicies(@AuthenticationPrincipal CustomUserDetails userDetails,
                               Authentication authentication,
                               Model model) {
        model.addAttribute("user", resolveUser(userDetails, authentication));
        model.addAttribute("policies", leavePolicyService.getAllPolicies());
        return "manager/policies"; // existing rich policy view
    }

    @PostMapping("/policies/{id}")
    public String updatePolicy(@PathVariable("id") Long id,
                               @RequestParam("defaultAllocatedDays") int defaultAllocatedDays,
                               @RequestParam(value = "excludeWeekends", defaultValue = "false") boolean excludeWeekends,
                               @RequestParam(value = "excludeHolidays", defaultValue = "false") boolean excludeHolidays,
                               @RequestParam(value = "maxConsecutiveDays", required = false) Integer maxConsecutiveDays,
                               @RequestParam(value = "active", defaultValue = "false") boolean active,
                               @RequestParam(value = "description", required = false) String description,
                               @AuthenticationPrincipal CustomUserDetails userDetails,
                               Authentication authentication,
                               RedirectAttributes redirectAttributes) {
        User admin = resolveUser(userDetails, authentication);
        LeavePolicy policy = leavePolicyService.getPolicyById(id);
        String policyDesc = (description != null && !description.isBlank()) ? description.trim() : policy.getDescription();
        leavePolicyService.updatePolicy(
                policy.getLeaveType(),
                defaultAllocatedDays,
                excludeWeekends,
                excludeHolidays,
                maxConsecutiveDays,
                policyDesc,
                active,
                admin.getEmail(),
                admin.getRole().name()
        );

        redirectAttributes.addFlashAttribute("successMessage", "Policy updated successfully.");
        return "redirect:/admin/policies";
    }

    // --- Holiday Calendar ---

    @GetMapping("/holidays")
    public String viewHolidays(@AuthenticationPrincipal CustomUserDetails userDetails,
                               Authentication authentication,
                               Model model) {
        model.addAttribute("user", resolveUser(userDetails, authentication));
        model.addAttribute("holidays", holidayService.getAllHolidays());
        return "admin/holidays";
    }

    @PostMapping("/holidays")
    public String addHoliday(@RequestParam("name") String name,
                             @RequestParam("holidayDate") LocalDate holidayDate,
                             @RequestParam(value = "description", required = false) String description,
                             @RequestParam(value = "optionalHoliday", defaultValue = "false") boolean optionalHoliday,
                             RedirectAttributes redirectAttributes) {
        try {
            holidayService.createHoliday(name, holidayDate, description, optionalHoliday);
            redirectAttributes.addFlashAttribute("successMessage", "Public holiday added successfully.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/holidays";
    }

    @PostMapping("/holidays/{id}/delete")
    public String deleteHoliday(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        holidayService.deleteHoliday(id);
        redirectAttributes.addFlashAttribute("successMessage", "Holiday removed successfully.");
        return "redirect:/admin/holidays";
    }

    // --- Operational Reports & CSV Export ---

    @GetMapping("/reports")
    public String viewReports(@AuthenticationPrincipal CustomUserDetails userDetails,
                             Authentication authentication,
                             Model model) {
        model.addAttribute("user", resolveUser(userDetails, authentication));
        model.addAttribute("statusCounts", reportService.getRequestCountsByStatus());
        model.addAttribute("departmentUsage", reportService.getLeaveUsageByDepartment());
        model.addAttribute("typeUsage", reportService.getLeaveUsageByType());
        model.addAttribute("monthlyTrends", reportService.getMonthlyLeaveTrends(LocalDate.now().getYear()));
        model.addAttribute("activeLeavesToday", reportService.getActiveAbsencesToday());
        model.addAttribute("allBalances", reportService.getAllEmployeeBalances());
        model.addAttribute("currentYear", LocalDate.now().getYear());
        return "admin/reports";
    }

    @GetMapping("/reports/export/requests.csv")
    public ResponseEntity<InputStreamResource> exportRequestsCsv() {
        List<LeaveRequest> requests = leaveService.getAllRequests();
        ByteArrayInputStream in = reportService.exportLeaveRequestsToCsv(requests);

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Disposition", "attachment; filename=leave_requests_report.csv");

        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(new InputStreamResource(in));
    }

    @GetMapping("/reports/export/balances.csv")
    public ResponseEntity<InputStreamResource> exportBalancesCsv() {
        List<LeaveBalance> balances = reportService.getAllEmployeeBalances();
        ByteArrayInputStream in = reportService.exportBalancesToCsv(balances);

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Disposition", "attachment; filename=leave_balances_report.csv");

        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(new InputStreamResource(in));
    }
}
