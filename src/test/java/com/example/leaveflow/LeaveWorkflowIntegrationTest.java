package com.example.leaveflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveRequestStatus;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.repository.LeaveBalanceRepository;
import com.example.leaveflow.repository.LeaveRequestRepository;
import com.example.leaveflow.repository.UserRepository;
import java.time.LocalDate;
import java.util.List;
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
class LeaveWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LeaveRequestRepository leaveRequestRepository;

    @Autowired
    private LeaveBalanceRepository leaveBalanceRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    @WithUserDetails("employee@leaveflow.com")
    @DisplayName("Employee should submit valid leave request successfully and redirect with flash message")
    void testEmployeeSubmitLeaveRequestSuccess() throws Exception {
        LocalDate start = LocalDate.now().plusDays(30);
        LocalDate end = LocalDate.now().plusDays(32); // 3 calendar days

        mockMvc.perform(post("/leave-requests")
                .with(csrf())
                .param("leaveType", "ANNUAL")
                .param("startDate", start.toString())
                .param("endDate", end.toString())
                .param("reason", "Family event"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/employee/dashboard"))
                .andExpect(flash().attributeExists("successMessage"));

        User employee = userRepository.findByEmail("employee@leaveflow.com").orElseThrow();
        List<LeaveRequest> requests = leaveRequestRepository.findByEmployeeOrderByCreatedAtDesc(employee);

        LeaveRequest latest = requests.get(0);
        assertEquals(LeaveType.ANNUAL, latest.getLeaveType());
        assertEquals(3, latest.getDaysRequested());
        assertEquals(LeaveRequestStatus.PENDING, latest.getStatus());
        assertEquals("Family event", latest.getReason());
    }

    @Test
    @WithUserDetails("employee@leaveflow.com")
    @DisplayName("Employee submitting start date after end date should show validation error")
    void testEmployeeSubmitInvalidDateRangeFails() throws Exception {
        LocalDate start = LocalDate.now().plusDays(20);
        LocalDate end = LocalDate.now().plusDays(15);

        mockMvc.perform(post("/leave-requests")
                .with(csrf())
                .param("leaveType", "ANNUAL")
                .param("startDate", start.toString())
                .param("endDate", end.toString())
                .param("reason", "Testing invalid dates"))
                .andExpect(status().isOk())
                .andExpect(view().name("employee/request-form"))
                .andExpect(model().hasErrors());
    }

    @Test
    @WithUserDetails("manager@leaveflow.com")
    @DisplayName("Manager should approve pending request, deducting balance and setting manager comment")
    void testManagerApproveRequestFlow() throws Exception {
        User employee = userRepository.findByEmail("employee@leaveflow.com").orElseThrow();

        // Sarah Connor's seeded Casual leave: 5 allocated, 0 used = 5 remaining
        LeaveBalance casualBalanceBefore = leaveBalanceRepository.findByUserIdAndLeaveType(employee.getId(), LeaveType.CASUAL).orElseThrow();
        int initialUsed = casualBalanceBefore.getUsedDays();

        // Seeded pending request #2 is Casual leave for 2 days
        List<LeaveRequest> pendingRequests = leaveRequestRepository.findByStatusOrderByCreatedAtAsc(LeaveRequestStatus.PENDING);
        LeaveRequest target = pendingRequests.stream()
                .filter(r -> r.getEmployee().getId().equals(employee.getId()))
                .findFirst().orElseThrow();

        mockMvc.perform(post("/manager/requests/" + target.getId() + "/approve")
                .with(csrf())
                .param("managerComment", "Approved by manager."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/manager/dashboard"))
                .andExpect(flash().attributeExists("successMessage"));

        LeaveRequest updated = leaveRequestRepository.findByIdWithDetails(target.getId()).orElseThrow();
        assertEquals(LeaveRequestStatus.APPROVED, updated.getStatus());
        assertEquals("Approved by manager.", updated.getManagerComment());
        assertNotNull(updated.getReviewedBy());
        assertEquals("Alex Vance", updated.getReviewedBy().getFullName());

        LeaveBalance casualBalanceAfter = leaveBalanceRepository.findByUserIdAndLeaveType(employee.getId(), LeaveType.CASUAL).orElseThrow();
        assertEquals(initialUsed + target.getDaysRequested(), casualBalanceAfter.getUsedDays());
    }

    @Test
    @WithUserDetails("manager@leaveflow.com")
    @DisplayName("Manager should reject pending request without deducting leave balance")
    void testManagerRejectRequestFlow() throws Exception {
        User employee = userRepository.findByEmail("employee@leaveflow.com").orElseThrow();
        LeaveBalance casualBalanceBefore = leaveBalanceRepository.findByUserIdAndLeaveType(employee.getId(), LeaveType.CASUAL).orElseThrow();
        int initialUsed = casualBalanceBefore.getUsedDays();

        List<LeaveRequest> pendingRequests = leaveRequestRepository.findByStatusOrderByCreatedAtAsc(LeaveRequestStatus.PENDING);
        LeaveRequest target = pendingRequests.stream()
                .filter(r -> r.getEmployee().getId().equals(employee.getId()))
                .findFirst().orElseThrow();

        mockMvc.perform(post("/manager/requests/" + target.getId() + "/reject")
                .with(csrf())
                .param("managerComment", "Sorry, staffing requirement."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/manager/dashboard"))
                .andExpect(flash().attributeExists("successMessage"));

        LeaveRequest updated = leaveRequestRepository.findById(target.getId()).orElseThrow();
        assertEquals(LeaveRequestStatus.REJECTED, updated.getStatus());
        assertEquals("Sorry, staffing requirement.", updated.getManagerComment());

        // Leave balance must remain untouched
        LeaveBalance casualBalanceAfter = leaveBalanceRepository.findByUserIdAndLeaveType(employee.getId(), LeaveType.CASUAL).orElseThrow();
        assertEquals(initialUsed, casualBalanceAfter.getUsedDays());
    }

    @Test
    @WithUserDetails("employee@leaveflow.com")
    @DisplayName("Employee cannot approve leave requests (403 Forbidden)")
    void testEmployeeCannotApproveRequests() throws Exception {
        mockMvc.perform(post("/manager/requests/1/approve")
                .with(csrf())
                .param("managerComment", "Illegal approval"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("john.doe@leaveflow.com")
    @DisplayName("Employee cannot access another employee's request details (403 Forbidden)")
    void testCrossEmployeeAccessDenied() throws Exception {
        User sarah = userRepository.findByEmail("employee@leaveflow.com").orElseThrow();
        List<LeaveRequest> sarahRequests = leaveRequestRepository.findByEmployeeOrderByCreatedAtDesc(sarah);
        Long sarahsRequestId = sarahRequests.get(0).getId();

        // John Doe attempts to view Sarah's request
        mockMvc.perform(get("/leave-requests/" + sarahsRequestId))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("employee@leaveflow.com")
    @DisplayName("Employee should cancel own pending leave request successfully")
    void testEmployeeCancelPendingRequestSuccess() throws Exception {
        User employee = userRepository.findByEmail("employee@leaveflow.com").orElseThrow();
        List<LeaveRequest> pendingRequests = leaveRequestRepository.findByEmployeeOrderByCreatedAtDesc(employee);
        LeaveRequest target = pendingRequests.stream()
                .filter(r -> r.getStatus() == LeaveRequestStatus.PENDING)
                .findFirst().orElseThrow();

        mockMvc.perform(post("/leave-requests/" + target.getId() + "/cancel")
                .with(csrf())
                .param("cancellationReason", "No longer required"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/employee/dashboard"))
                .andExpect(flash().attributeExists("successMessage"));

        LeaveRequest updated = leaveRequestRepository.findById(target.getId()).orElseThrow();
        assertEquals(LeaveRequestStatus.CANCELLED, updated.getStatus());
        assertEquals("No longer required", updated.getCancellationReason());
    }

    @Test
    @WithUserDetails("john.doe@leaveflow.com")
    @DisplayName("Employee cannot cancel another employee's leave request")
    void testCrossEmployeeCancelDenied() throws Exception {
        User sarah = userRepository.findByEmail("employee@leaveflow.com").orElseThrow();
        List<LeaveRequest> sarahRequests = leaveRequestRepository.findByEmployeeOrderByCreatedAtDesc(sarah);
        Long sarahsRequestId = sarahRequests.get(0).getId();

        mockMvc.perform(post("/leave-requests/" + sarahsRequestId + "/cancel")
                .with(csrf())
                .param("cancellationReason", "Malicious cancel"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("employee@leaveflow.com")
    @DisplayName("Authenticated user can view team calendar")
    void testCalendarAccess() throws Exception {
        mockMvc.perform(get("/calendar"))
                .andExpect(status().isOk())
                .andExpect(view().name("calendar/calendar"))
                .andExpect(model().attributeExists("currentYear", "currentMonth", "approvedLeaves"));
    }

    @Test
    @WithUserDetails("employee@leaveflow.com")
    @DisplayName("Employee cannot view manager audit logs (403 Forbidden)")
    void testEmployeeCannotAccessAuditLogs() throws Exception {
        mockMvc.perform(get("/manager/audit-logs"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("manager@leaveflow.com")
    @DisplayName("Manager can view audit logs")
    void testManagerCanAccessAuditLogs() throws Exception {
        mockMvc.perform(get("/manager/audit-logs"))
                .andExpect(status().isOk())
                .andExpect(view().name("manager/audit-logs"))
                .andExpect(model().attributeExists("auditPage"));
    }
}
