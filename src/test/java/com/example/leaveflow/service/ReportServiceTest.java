package com.example.leaveflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveRequestStatus;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.repository.LeaveBalanceRepository;
import com.example.leaveflow.repository.LeaveRequestRepository;
import com.example.leaveflow.repository.UserRepository;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Mock
    private LeaveBalanceRepository leaveBalanceRepository;

    @Mock
    private UserRepository userRepository;

    private ReportService reportService;

    @BeforeEach
    void setUp() {
        reportService = new ReportService(leaveRequestRepository, leaveBalanceRepository, userRepository);
    }

    @Test
    @DisplayName("Should aggregate request counts by status correctly")
    void testGetRequestCountsByStatus() {
        when(leaveRequestRepository.countByStatus(LeaveRequestStatus.PENDING)).thenReturn(5L);
        when(leaveRequestRepository.countByStatus(LeaveRequestStatus.APPROVED)).thenReturn(12L);
        when(leaveRequestRepository.countByStatus(LeaveRequestStatus.REJECTED)).thenReturn(2L);
        when(leaveRequestRepository.countByStatus(LeaveRequestStatus.CANCELLED)).thenReturn(1L);

        Map<String, Long> counts = reportService.getRequestCountsByStatus();
        assertEquals(5L, counts.get("PENDING"));
        assertEquals(12L, counts.get("APPROVED"));
        assertEquals(2L, counts.get("REJECTED"));
        assertEquals(1L, counts.get("CANCELLED"));
        assertEquals(20L, counts.get("TOTAL"));
    }

    @Test
    @DisplayName("Should generate valid CSV output for leave requests report")
    void testExportLeaveRequestsToCsv() throws Exception {
        User emp = new User("LF-EMP001", "Sarah Connor", "sarah@leaveflow.com", "hash", "Engineering", "Dev", null, null, Role.ROLE_EMPLOYEE, true);
        LeaveRequest req = new LeaveRequest(emp, LeaveType.ANNUAL, LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4), 3, "Vacation");
        req.setId(101L);
        req.setStatus(LeaveRequestStatus.APPROVED);

        ByteArrayInputStream in = reportService.exportLeaveRequestsToCsv(Collections.singletonList(req));
        assertNotNull(in);

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            assertTrue(header.contains("Request ID"));
            assertTrue(header.contains("Employee Code"));
            assertTrue(header.contains("Status"));

            String row = reader.readLine();
            assertTrue(row.contains("101"));
            assertTrue(row.contains("LF-EMP001"));
            assertTrue(row.contains("Sarah Connor"));
            assertTrue(row.contains("ANNUAL"));
            assertTrue(row.contains("APPROVED"));
        }
    }

    @Test
    @DisplayName("Should generate valid CSV output for leave balances report")
    void testExportBalancesToCsv() throws Exception {
        User emp = new User("LF-EMP002", "John Doe", "john@leaveflow.com", "hash", "QA", "Tester", null, null, Role.ROLE_EMPLOYEE, true);
        LeaveBalance bal = new LeaveBalance(emp, LeaveType.ANNUAL, 20, 5);

        ByteArrayInputStream in = reportService.exportBalancesToCsv(Collections.singletonList(bal));
        assertNotNull(in);

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            assertTrue(header.contains("Employee Code"));
            assertTrue(header.contains("Allocated Days"));
            assertTrue(header.contains("Remaining Days"));

            String row = reader.readLine();
            assertTrue(row.contains("LF-EMP002"));
            assertTrue(row.contains("John Doe"));
            assertTrue(row.contains("QA"));
            assertTrue(row.contains("20")); // allocated
            assertTrue(row.contains("5"));  // used
            assertTrue(row.contains("15")); // remaining
        }
    }

    @Test
    @DisplayName("Should aggregate department leave usage")
    void testGetLeaveUsageByDepartment() {
        Object[] row1 = new Object[]{"Engineering", 5L, 15L};
        Object[] row2 = new Object[]{"Marketing", 2L, 6L};
        when(leaveRequestRepository.sumApprovedDaysByDepartment()).thenReturn(Arrays.asList(row1, row2));

        List<Map<String, Object>> result = reportService.getLeaveUsageByDepartment();
        assertEquals(2, result.size());
        assertEquals("Engineering", result.get(0).get("department"));
        assertEquals(15L, result.get(0).get("days"));
    }
}
