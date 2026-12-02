package com.example.leaveflow.controller;

import com.example.leaveflow.entity.Holiday;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.repository.HolidayRepository;
import com.example.leaveflow.security.CustomUserDetails;
import com.example.leaveflow.service.LeaveService;
import com.example.leaveflow.service.UserService;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class CalendarController {

    private final LeaveService leaveService;
    private final UserService userService;
    private final HolidayRepository holidayRepository;

    public CalendarController(LeaveService leaveService,
                              UserService userService,
                              @Autowired(required = false) HolidayRepository holidayRepository) {
        this.leaveService = leaveService;
        this.userService = userService;
        this.holidayRepository = holidayRepository;
    }

    @GetMapping("/calendar")
    public String showCalendar(
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "month", required = false) Integer month,
            @RequestParam(value = "department", required = false) String department,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication,
            Model model) {

        LocalDate now = LocalDate.now();
        int targetYear = (year != null && year >= 2020 && year <= 2040) ? year : now.getYear();
        int targetMonth = (month != null && month >= 1 && month <= 12) ? month : now.getMonthValue();

        YearMonth yearMonth = YearMonth.of(targetYear, targetMonth);
        YearMonth prevMonth = yearMonth.minusMonths(1);
        YearMonth nextMonth = yearMonth.plusMonths(1);

        LocalDate monthStart = yearMonth.atDay(1);
        LocalDate monthEnd = yearMonth.atEndOfMonth();

        List<LeaveRequest> approvedLeaves = leaveService.getApprovedLeavesForMonth(targetYear, targetMonth);

        // Filter by department if specified
        if (department != null && !department.isBlank() && !department.equalsIgnoreCase("ALL")) {
            approvedLeaves = approvedLeaves.stream()
                    .filter(r -> r.getEmployee() != null && department.equalsIgnoreCase(r.getEmployee().getDepartment()))
                    .collect(Collectors.toList());
        }

        // Map calendar day number (1..lengthOfMonth) to list of requests on that day
        Map<Integer, List<LeaveRequest>> dayToLeaves = new HashMap<>();
        for (int d = 1; d <= yearMonth.lengthOfMonth(); d++) {
            LocalDate date = yearMonth.atDay(d);
            List<LeaveRequest> onLeave = new ArrayList<>();
            for (LeaveRequest req : approvedLeaves) {
                if (!date.isBefore(req.getStartDate()) && !date.isAfter(req.getEndDate())) {
                    onLeave.add(req);
                }
            }
            dayToLeaves.put(d, onLeave);
        }

        // Fetch company holidays in this month
        Map<Integer, Holiday> dayToHoliday = new HashMap<>();
        List<Holiday> holidaysInMonth = new ArrayList<>();
        if (holidayRepository != null) {
            holidaysInMonth = holidayRepository.findByHolidayDateBetweenAndActiveTrue(monthStart, monthEnd);
            for (Holiday h : holidaysInMonth) {
                dayToHoliday.put(h.getHolidayDate().getDayOfMonth(), h);
            }
        }

        int startDayOfWeek = yearMonth.atDay(1).getDayOfWeek().getValue(); // 1 = Monday, 7 = Sunday
        int totalDays = yearMonth.lengthOfMonth();

        Object principal = userDetails != null ? userDetails : userService.getByEmail(authentication.getName());

        model.addAttribute("user", principal);
        model.addAttribute("currentYear", targetYear);
        model.addAttribute("currentMonth", targetMonth);
        model.addAttribute("monthName", yearMonth.getMonth().name());
        model.addAttribute("prevYear", prevMonth.getYear());
        model.addAttribute("prevMonth", prevMonth.getMonthValue());
        model.addAttribute("nextYear", nextMonth.getYear());
        model.addAttribute("nextMonth", nextMonth.getMonthValue());
        model.addAttribute("startDayOfWeek", startDayOfWeek);
        model.addAttribute("totalDays", totalDays);
        model.addAttribute("dayToLeaves", dayToLeaves);
        model.addAttribute("dayToHoliday", dayToHoliday);
        model.addAttribute("holidaysInMonth", holidaysInMonth);
        model.addAttribute("approvedLeaves", approvedLeaves);
        model.addAttribute("selectedDepartment", department);
        model.addAttribute("departments", userService.getDistinctDepartments());

        return "calendar/calendar";
    }
}
