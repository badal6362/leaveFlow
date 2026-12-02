package com.example.leaveflow.controller;

import com.example.leaveflow.entity.User;
import com.example.leaveflow.security.CustomUserDetails;
import com.example.leaveflow.service.NotificationService;
import com.example.leaveflow.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Controller advice to supply navigation-wide attributes such as unread notification badges
 * and current request URI across all Thymeleaf MVC views without duplicating service calls.
 */
@ControllerAdvice(basePackages = "com.example.leaveflow.controller")
public class NavigationModelAdvice {

    private final NotificationService notificationService;
    private final UserService userService;

    public NavigationModelAdvice(NotificationService notificationService, UserService userService) {
        this.notificationService = notificationService;
        this.userService = userService;
    }

    @ModelAttribute("currentPath")
    public String addCurrentPath(HttpServletRequest request) {
        return request != null ? request.getRequestURI() : "";
    }

    @ModelAttribute("unreadNotificationCount")
    public long addUnreadNotificationCount(@AuthenticationPrincipal CustomUserDetails userDetails,
                                           Authentication authentication) {
        if (userDetails != null) {
            return notificationService.getUnreadCount(userDetails.getId());
        } else if (authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getPrincipal())) {
            try {
                User user = userService.getByEmail(authentication.getName());
                return notificationService.getUnreadCount(user.getId());
            } catch (Exception ignored) {
                return 0L;
            }
        }
        return 0L;
    }
}
