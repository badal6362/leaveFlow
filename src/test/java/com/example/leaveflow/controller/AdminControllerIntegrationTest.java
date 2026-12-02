package com.example.leaveflow.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.repository.LeaveBalanceRepository;
import com.example.leaveflow.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AdminControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private LeaveBalanceRepository leaveBalanceRepository;

    @Test
    @WithUserDetails("admin@leaveflow.com")
    @DisplayName("Admin can view HR admin dashboard with summary metrics")
    void testAdminAccessDashboard() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dashboard"))
                .andExpect(model().attributeExists("statusCounts", "totalUsers", "activeUsers"));
    }

    @Test
    @WithUserDetails("admin@leaveflow.com")
    @DisplayName("Admin can view employee directory")
    void testAdminAccessEmployees() throws Exception {
        mockMvc.perform(get("/admin/employees"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/employees"))
                .andExpect(model().attributeExists("employeesPage", "departments", "roles"));
    }

    @Test
    @WithUserDetails("admin@leaveflow.com")
    @DisplayName("Admin can register new employee with automatic balance initialization")
    void testAdminCreateEmployeeSuccess() throws Exception {
        mockMvc.perform(post("/admin/employees")
                .with(csrf())
                .param("employeeCode", "LF-TEST99")
                .param("fullName", "Alan Turing")
                .param("email", "alan.turing@leaveflow.com")
                .param("password", "secure123")
                .param("department", "Research")
                .param("jobTitle", "Scientist")
                .param("phone", "+1-555-0001")
                .param("role", "ROLE_EMPLOYEE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/employees"))
                .andExpect(flash().attributeExists("successMessage"));

        Optional<User> created = userRepository.findByEmail("alan.turing@leaveflow.com");
        assertTrue(created.isPresent());
        assertEquals("LF-TEST99", created.get().getEmployeeCode());
        assertEquals("Research", created.get().getDepartment());
        assertEquals(Role.ROLE_EMPLOYEE, created.get().getRole());

        // Verify balances were initialized
        var balances = leaveBalanceRepository.findByUserId(created.get().getId());
        assertFalse(balances.isEmpty());
    }

    @Test
    @WithUserDetails("admin@leaveflow.com")
    @DisplayName("Admin can toggle employee account status without deleting records")
    void testAdminToggleEmployeeStatus() throws Exception {
        User employee = userRepository.findByEmail("employee@leaveflow.com").orElseThrow();
        assertTrue(employee.isActive());

        mockMvc.perform(post("/admin/employees/" + employee.getId() + "/toggle-status")
                .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/employees"))
                .andExpect(flash().attributeExists("successMessage"));

        User toggled = userRepository.findById(employee.getId()).orElseThrow();
        assertFalse(toggled.isActive());
    }

    @Test
    @WithUserDetails("admin@leaveflow.com")
    @DisplayName("Admin can adjust employee leave balances with recorded reason")
    void testAdminAdjustLeaveBalance() throws Exception {
        User employee = userRepository.findByEmail("employee@leaveflow.com").orElseThrow();

        mockMvc.perform(post("/admin/employees/" + employee.getId() + "/balances")
                .with(csrf())
                .param("leaveType", "ANNUAL")
                .param("allocatedDays", "25")
                .param("usedDays", "3")
                .param("reason", "Special executive carryover adjustment"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/employees/" + employee.getId() + "/balances"))
                .andExpect(flash().attributeExists("successMessage"));

        LeaveBalance updated = leaveBalanceRepository.findByUserIdAndLeaveType(employee.getId(), LeaveType.ANNUAL).orElseThrow();
        assertEquals(25, updated.getAllocatedDays());
        assertEquals(3, updated.getUsedDays());
        assertEquals(22, updated.getRemainingDays());
    }

    @Test
    @WithUserDetails("admin@leaveflow.com")
    @DisplayName("Admin can access operational reports and download CSV exports")
    void testAdminReportsAndCsvExports() throws Exception {
        mockMvc.perform(get("/admin/reports"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/reports"))
                .andExpect(model().attributeExists("statusCounts", "departmentUsage", "typeUsage"));

        mockMvc.perform(get("/admin/reports/export/requests.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=leave_requests_report.csv"));

        mockMvc.perform(get("/admin/reports/export/balances.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=leave_balances_report.csv"));
    }

    @Test
    @WithUserDetails("employee@leaveflow.com")
    @DisplayName("Employee cannot access HR admin dashboard (403 Forbidden)")
    void testEmployeeCannotAccessAdminDashboard() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Unauthenticated user is redirected to login when accessing admin dashboard")
    void testAnonymousCannotAccessAdminDashboard() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    @WithUserDetails("admin@leaveflow.com")
    @DisplayName("Admin balance adjustment rejects used days exceeding allocated days cleanly")
    void testAdminAdjustLeaveBalanceUsedExceedsAllocatedShowsError() throws Exception {
        User employee = userRepository.findByEmail("employee@leaveflow.com").orElseThrow();

        mockMvc.perform(post("/admin/employees/" + employee.getId() + "/balances")
                .with(csrf())
                .param("leaveType", "ANNUAL")
                .param("allocatedDays", "10")
                .param("usedDays", "15")
                .param("reason", "Invalid adjustment test"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/employees/" + employee.getId() + "/balances"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    @WithUserDetails("admin@leaveflow.com")
    @DisplayName("Admin can create multiple employees with blank employeeCode without unique constraint collision")
    void testAdminCreateMultipleEmployeesWithBlankEmployeeCode() throws Exception {
        mockMvc.perform(post("/admin/employees")
                .with(csrf())
                .param("employeeCode", "")
                .param("fullName", "Grace Hopper")
                .param("email", "grace.hopper@leaveflow.com")
                .param("password", "secure123")
                .param("role", "ROLE_EMPLOYEE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/employees"));

        mockMvc.perform(post("/admin/employees")
                .with(csrf())
                .param("employeeCode", "   ")
                .param("fullName", "Ada Lovelace")
                .param("email", "ada.lovelace@leaveflow.com")
                .param("password", "secure123")
                .param("role", "ROLE_EMPLOYEE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/employees"));

        User grace = userRepository.findByEmail("grace.hopper@leaveflow.com").orElseThrow();
        User ada = userRepository.findByEmail("ada.lovelace@leaveflow.com").orElseThrow();
        assertNotNull(grace.getEmployeeCode());
        assertNotNull(ada.getEmployeeCode());
        assertTrue(grace.getEmployeeCode().startsWith("LF-"));
        assertTrue(ada.getEmployeeCode().startsWith("LF-"));
        assertFalse(grace.getEmployeeCode().equals(ada.getEmployeeCode()));
    }
}
