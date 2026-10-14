package com.example.leaveflow.controller.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveRequestStatus;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.repository.LeaveRequestRepository;
import com.example.leaveflow.repository.UserRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class LeaveRequestApiControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LeaveRequestRepository leaveRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    @WithUserDetails("employee@leaveflow.com")
    @DisplayName("API: GET /api/v1/balances/my returns 200 and balance array")
    void testGetMyBalancesApi() throws Exception {
        mockMvc.perform(get("/api/v1/balances/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].leaveType").exists())
                .andExpect(jsonPath("$[0].remainingDays").exists());
    }

    @Test
    @WithUserDetails("employee@leaveflow.com")
    @DisplayName("API: GET /api/v1/leave-requests/my returns 200 and paginated content")
    void testGetMyRequestsApi() throws Exception {
        mockMvc.perform(get("/api/v1/leave-requests/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").isNumber());
    }

    @Test
    @WithUserDetails("employee@leaveflow.com")
    @DisplayName("API: POST /api/v1/leave-requests submits request and returns 201 Created")
    void testSubmitRequestApi() throws Exception {
        LocalDate start = LocalDate.now().plusDays(25);
        LocalDate end = LocalDate.now().plusDays(27);

        String jsonPayload = String.format("""
                {
                    "leaveType": "ANNUAL",
                    "startDate": "%s",
                    "endDate": "%s",
                    "reason": "API Submitted vacation"
                }
                """, start, end);

        mockMvc.perform(post("/api/v1/leave-requests")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.daysRequested").value(3));
    }

    @Test
    @WithUserDetails("manager@leaveflow.com")
    @DisplayName("API: POST /api/v1/leave-requests/{id}/review approves pending request")
    void testManagerReviewApiApprove() throws Exception {
        User employee = userRepository.findByEmail("employee@leaveflow.com").orElseThrow();
        List<LeaveRequest> requests = leaveRequestRepository.findByEmployeeOrderByCreatedAtDesc(employee);
        LeaveRequest target = requests.stream()
                .filter(r -> r.getStatus() == LeaveRequestStatus.PENDING)
                .findFirst().orElseThrow();

        String reviewPayload = """
                {
                    "action": "APPROVE",
                    "managerComment": "Approved via REST API"
                }
                """;

        mockMvc.perform(post("/api/v1/leave-requests/" + target.getId() + "/review")
                .contentType(MediaType.APPLICATION_JSON)
                .content(reviewPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.managerComment").value("Approved via REST API"));
    }

    @Test
    @WithUserDetails("employee@leaveflow.com")
    @DisplayName("API: Employee cannot access manager pending queue (403 Forbidden)")
    void testEmployeeCannotAccessPendingQueueApi() throws Exception {
        mockMvc.perform(get("/api/v1/leave-requests/pending"))
                .andExpect(status().isForbidden());
    }
}
