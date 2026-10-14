package com.example.leaveflow.controller;

import com.example.leaveflow.dto.LeaveBalanceDto;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.security.CustomUserDetails;
import com.example.leaveflow.service.LeaveService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/employee")
public class EmployeeController {

    private final LeaveService leaveService;
    private final com.example.leaveflow.service.UserService userService;

    public EmployeeController(LeaveService leaveService, com.example.leaveflow.service.UserService userService) {
        this.leaveService = leaveService;
        this.userService = userService;
    }

    @RequestMapping(value = "/dashboard", method = {org.springframework.web.bind.annotation.RequestMethod.GET, org.springframework.web.bind.annotation.RequestMethod.POST})
    public String dashboard(@AuthenticationPrincipal CustomUserDetails userDetails,
                            org.springframework.security.core.Authentication authentication,
                            Model model) {
        Long employeeId;
        if (userDetails != null) {
            employeeId = userDetails.getId();
            model.addAttribute("user", userDetails);
        } else {
            com.example.leaveflow.entity.User user = userService.getByEmail(authentication.getName());
            employeeId = user.getId();
            model.addAttribute("user", user);
        }
        List<LeaveBalanceDto> balances = leaveService.getEmployeeBalances(employeeId);
        List<LeaveRequest> requests = leaveService.getEmployeeRequests(employeeId);

        model.addAttribute("balances", balances);
        model.addAttribute("requests", requests);
        return "employee/dashboard";
    }
}
