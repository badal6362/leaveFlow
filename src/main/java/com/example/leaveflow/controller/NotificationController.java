package com.example.leaveflow.controller;

import com.example.leaveflow.entity.Notification;
import com.example.leaveflow.security.CustomUserDetails;
import com.example.leaveflow.service.NotificationService;
import com.example.leaveflow.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final UserService userService;

    public NotificationController(NotificationService notificationService, UserService userService) {
        this.notificationService = notificationService;
        this.userService = userService;
    }

    private Long resolveUserId(CustomUserDetails userDetails, Authentication authentication) {
        if (userDetails != null) {
            return userDetails.getId();
        }
        return userService.getByEmail(authentication.getName()).getId();
    }

    @GetMapping
    public String listNotifications(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication,
            Model model) {

        Long userId = resolveUserId(userDetails, authentication);
        Object principal = userDetails != null ? userDetails : userService.getByEmail(authentication.getName());

        Pageable pageable = PageRequest.of(Math.max(0, page), size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Notification> notificationPage = notificationService.getUserNotifications(userId, pageable);

        model.addAttribute("user", principal);
        model.addAttribute("notificationPage", notificationPage);
        model.addAttribute("unreadCount", notificationService.getUnreadCount(userId));
        return "notifications/list";
    }

    @PostMapping("/{id}/read")
    public String markNotificationRead(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication) {

        Long userId = resolveUserId(userDetails, authentication);
        notificationService.markAsRead(id, userId);
        return "redirect:/notifications";
    }

    @PostMapping("/read-all")
    public String markAllRead(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        Long userId = resolveUserId(userDetails, authentication);
        notificationService.markAllAsRead(userId);
        redirectAttributes.addFlashAttribute("successMessage", "All notifications marked as read.");
        return "redirect:/notifications";
    }
}
