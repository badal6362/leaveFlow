package com.example.leaveflow.controller;

import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.security.CustomUserDetails;
import com.example.leaveflow.service.LeaveService;
import com.example.leaveflow.service.UserService;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    public CalendarController(LeaveService leaveService, UserService userService) {
        this.leaveService = leaveService;
        this.userService = userService;
    }

    @GetMapping("/calendar")
    public String showCalendar(
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "month", required = false) Integer month,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication,
            Model model) {

        LocalDate now = LocalDate.now();
        int targetYear = (year != null && year >= 2020 && year <= 2040) ? year : now.getYear();
        int targetMonth = (month != null && month >= 1 && month <= 12) ? month : now.getMonthValue();

        YearMonth yearMonth = YearMonth.of(targetYear, targetMonth);
        YearMonth prevMonth = yearMonth.minusMonths(1);
        YearMonth nextMonth = yearMonth.plusMonths(1);

        List<LeaveRequest> approvedLeaves = leaveService.getApprovedLeavesForMonth(targetYear, targetMonth);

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
        model.addAttribute("approvedLeaves", approvedLeaves);

        return "calendar/calendar";
    }
}
