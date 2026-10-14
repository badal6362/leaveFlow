package com.example.leaveflow.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Login page should be publicly accessible")
    void testLoginPageAccessible() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Unauthenticated request to employee dashboard should redirect to login")
    void testUnauthenticatedEmployeeDashboardRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/employee/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @DisplayName("Unauthenticated request to manager dashboard should redirect to login")
    void testUnauthenticatedManagerDashboardRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/manager/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithMockUser(username = "employee@leaveflow.com", roles = {"EMPLOYEE"})
    @DisplayName("Authenticated employee should access employee dashboard")
    void testAuthenticatedEmployeeDashboardAccess() throws Exception {
        mockMvc.perform(get("/employee/dashboard"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "employee@leaveflow.com", roles = {"EMPLOYEE"})
    @DisplayName("Employee role should be forbidden (403) from accessing manager dashboard")
    void testEmployeeForbiddenFromManagerDashboard() throws Exception {
        mockMvc.perform(get("/manager/dashboard"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "manager@leaveflow.com", roles = {"MANAGER"})
    @DisplayName("Manager role should access manager dashboard successfully")
    void testManagerAccessManagerDashboard() throws Exception {
        mockMvc.perform(get("/manager/dashboard"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "employee@leaveflow.com", roles = {"EMPLOYEE"})
    @DisplayName("POST request without CSRF token should be rejected with 403 Forbidden")
    void testPostWithoutCsrfTokenForbidden() throws Exception {
        mockMvc.perform(post("/leave-requests")
                .param("leaveType", "ANNUAL")
                .param("startDate", "2026-11-01")
                .param("endDate", "2026-11-02")
                .param("reason", "Personal day"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "employee@leaveflow.com", roles = {"EMPLOYEE"})
    @DisplayName("POST logout with CSRF token should redirect to login?logout=true")
    void testLogoutWithCsrfSuccess() throws Exception {
        mockMvc.perform(post("/logout").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout=true"));
    }
}
