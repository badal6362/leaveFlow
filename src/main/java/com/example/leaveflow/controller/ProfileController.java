package com.example.leaveflow.controller;

import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.security.CustomUserDetails;
import com.example.leaveflow.service.UserService;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/profile")
public class ProfileController {

    private final UserService userService;

    public ProfileController(UserService userService) {
        this.userService = userService;
    }

    private User resolveUser(CustomUserDetails userDetails, Authentication authentication) {
        if (userDetails != null) {
            return userService.getById(userDetails.getId());
        }
        return userService.getByEmail(authentication.getName());
    }

    @GetMapping
    public String viewProfile(@AuthenticationPrincipal CustomUserDetails userDetails,
                              Authentication authentication,
                              Model model) {
        User user = resolveUser(userDetails, authentication);
        List<LeaveBalance> balances = userService.getUserBalances(user.getId());

        model.addAttribute("user", user);
        model.addAttribute("balances", balances);
        return "profile/profile";
    }

    @PostMapping
    public String updateProfile(@RequestParam("phone") String phone,
                                @RequestParam(value = "jobTitle", required = false) String jobTitle,
                                @AuthenticationPrincipal CustomUserDetails userDetails,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        User user = resolveUser(userDetails, authentication);
        userService.updateProfile(user.getId(), phone, jobTitle);

        redirectAttributes.addFlashAttribute("successMessage", "Profile details updated successfully.");
        return "redirect:/profile";
    }
}
