package com.example.leaveflow.service;

import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveRequestStatus;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.repository.LeaveBalanceRepository;
import com.example.leaveflow.repository.LeaveRequestRepository;
import com.example.leaveflow.repository.UserRepository;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final UserRepository userRepository;

    public ReportService(LeaveRequestRepository leaveRequestRepository,
                         LeaveBalanceRepository leaveBalanceRepository,
                         UserRepository userRepository) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getRequestCountsByStatus() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("PENDING", leaveRequestRepository.countByStatus(LeaveRequestStatus.PENDING));
        counts.put("APPROVED", leaveRequestRepository.countByStatus(LeaveRequestStatus.APPROVED));
        counts.put("REJECTED", leaveRequestRepository.countByStatus(LeaveRequestStatus.REJECTED));
        counts.put("CANCELLED", leaveRequestRepository.countByStatus(LeaveRequestStatus.CANCELLED));
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        counts.put("TOTAL", total);
        return counts;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getLeaveUsageByDepartment() {
        List<Object[]> raw = leaveRequestRepository.sumApprovedDaysByDepartment();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : raw) {
            String dept = row[0] != null ? (String) row[0] : "Unassigned";
            long count = ((Number) row[1]).longValue();
            long days = ((Number) row[2]).longValue();
            Map<String, Object> map = new HashMap<>();
            map.put("department", dept);
            map.put("count", count);
            map.put("days", days);
            result.add(map);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getLeaveUsageByType() {
        List<Object[]> raw = leaveRequestRepository.sumApprovedDaysByLeaveType();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : raw) {
            LeaveType type = (LeaveType) row[0];
            long count = ((Number) row[1]).longValue();
            long days = ((Number) row[2]).longValue();
            Map<String, Object> map = new HashMap<>();
            map.put("type", type.name());
            map.put("displayName", type.getDisplayName());
            map.put("count", count);
            map.put("days", days);
            result.add(map);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMonthlyLeaveTrends(int year) {
        LocalDate startOfYear = LocalDate.of(year, 1, 1);
        LocalDate endOfYear = LocalDate.of(year, 12, 31);
        List<LeaveRequest> approvedInYear = leaveRequestRepository.findApprovedRequestsInDateRange(startOfYear, endOfYear);

        // Group by month
        Map<Month, Integer> daysByMonth = new LinkedHashMap<>();
        Map<Month, Integer> countByMonth = new LinkedHashMap<>();
        for (Month m : Month.values()) {
            daysByMonth.put(m, 0);
            countByMonth.put(m, 0);
        }

        for (LeaveRequest req : approvedInYear) {
            Month m = req.getStartDate().getMonth();
            daysByMonth.put(m, daysByMonth.get(m) + req.getDaysRequested());
            countByMonth.put(m, countByMonth.get(m) + 1);
        }

        List<Map<String, Object>> trends = new ArrayList<>();
        for (Month m : Month.values()) {
            Map<String, Object> item = new HashMap<>();
            item.put("month", m.getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
            item.put("days", daysByMonth.get(m));
            item.put("count", countByMonth.get(m));
            trends.add(item);
        }
        return trends;
    }

    @Transactional(readOnly = true)
    public List<LeaveRequest> getActiveAbsencesToday() {
        return leaveRequestRepository.findActiveLeavesOnDate(LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<LeaveBalance> getAllEmployeeBalances() {
        return leaveBalanceRepository.findAllWithUser();
    }

    @Transactional(readOnly = true)
    public ByteArrayInputStream exportLeaveRequestsToCsv(List<LeaveRequest> requests) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8)) {
            // CSV Header
            writer.println("Request ID,Employee Code,Employee Name,Department,Leave Type,Start Date,End Date,Days Requested,Status,Reviewed By,Reviewed At,Reason,Manager Comment");

            for (LeaveRequest r : requests) {
                String employeeCode = r.getEmployee() != null && r.getEmployee().getEmployeeCode() != null ? r.getEmployee().getEmployeeCode() : "N/A";
                String employeeName = r.getEmployee() != null ? r.getEmployee().getFullName() : "N/A";
                String department = r.getEmployee() != null && r.getEmployee().getDepartment() != null ? r.getEmployee().getDepartment() : "N/A";
                String reviewedBy = r.getReviewedBy() != null ? r.getReviewedBy().getFullName() : "N/A";
                String reviewedAt = r.getReviewedAt() != null ? r.getReviewedAt().toString() : "N/A";

                writer.printf("%d,\"%s\",\"%s\",\"%s\",%s,%s,%s,%d,%s,\"%s\",\"%s\",\"%s\",\"%s\"%n",
                        r.getId(),
                        escapeCsv(employeeCode),
                        escapeCsv(employeeName),
                        escapeCsv(department),
                        r.getLeaveType().name(),
                        r.getStartDate(),
                        r.getEndDate(),
                        r.getDaysRequested(),
                        r.getStatus().name(),
                        escapeCsv(reviewedBy),
                        escapeCsv(reviewedAt),
                        escapeCsv(r.getReason()),
                        escapeCsv(r.getManagerComment() != null ? r.getManagerComment() : "")
                );
            }
        }
        return new ByteArrayInputStream(out.toByteArray());
    }

    @Transactional(readOnly = true)
    public ByteArrayInputStream exportBalancesToCsv(List<LeaveBalance> balances) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8)) {
            // CSV Header
            writer.println("Employee Code,Employee Name,Department,Leave Type,Allocated Days,Used Days,Remaining Days");

            for (LeaveBalance b : balances) {
                String code = b.getUser() != null && b.getUser().getEmployeeCode() != null ? b.getUser().getEmployeeCode() : "N/A";
                String name = b.getUser() != null ? b.getUser().getFullName() : "N/A";
                String dept = b.getUser() != null && b.getUser().getDepartment() != null ? b.getUser().getDepartment() : "N/A";

                writer.printf("\"%s\",\"%s\",\"%s\",%s,%d,%d,%d%n",
                        escapeCsv(code),
                        escapeCsv(name),
                        escapeCsv(dept),
                        b.getLeaveType().name(),
                        b.getAllocatedDays(),
                        b.getUsedDays(),
                        b.getRemainingDays()
                );
            }
        }
        return new ByteArrayInputStream(out.toByteArray());
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        return value.replace("\"", "\"\"");
    }
}
