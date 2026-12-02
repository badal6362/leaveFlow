package com.example.leaveflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.leaveflow.entity.Notification;
import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.repository.NotificationRepository;
import com.example.leaveflow.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NotificationService notificationService;

    private User employee;
    private User manager;
    private Notification sampleNotification;

    @BeforeEach
    void setUp() {
        employee = new User("Sarah Connor", "employee@leaveflow.com", "hash", Role.ROLE_EMPLOYEE, true);
        employee.setId(10L);

        manager = new User("Alex Vance", "manager@leaveflow.com", "hash", Role.ROLE_MANAGER, true);
        manager.setId(99L);

        sampleNotification = new Notification(employee, "Leave Approved", "Your leave was approved", "/employee/requests/1");
        sampleNotification.setId(101L);
    }

    @Test
    @DisplayName("Should create and persist notification for recipient")
    void testSendNotification() {
        when(notificationRepository.save(any(Notification.class))).thenAnswer(i -> i.getArgument(0));

        Notification created = notificationService.sendNotification(
                employee, "Leave Request Approved", "Request #1 approved", "/employee/requests/1");

        assertNotNull(created);
        assertEquals(employee, created.getRecipient());
        assertEquals("Leave Request Approved", created.getTitle());
        assertFalse(created.isRead());
        verify(notificationRepository, times(1)).save(any(Notification.class));
    }

    @Test
    @DisplayName("Should return count of unread notifications for a user")
    void testGetUnreadCount() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(notificationRepository.countByRecipientAndIsReadFalse(employee)).thenReturn(3L);

        long count = notificationService.getUnreadCount(10L);
        assertEquals(3L, count);
    }

    @Test
    @DisplayName("Should return paginated notifications for recipient")
    void testGetUserNotificationsPaged() {
        Pageable pageable = PageRequest.of(0, 5);
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(notificationRepository.findByRecipientOrderByCreatedAtDesc(employee, pageable))
                .thenReturn(new PageImpl<>(List.of(sampleNotification)));

        Page<Notification> result = notificationService.getUserNotifications(10L, pageable);
        assertEquals(1, result.getTotalElements());
        assertEquals(sampleNotification, result.getContent().get(0));
    }

    @Test
    @DisplayName("Should mark notification as read when owned by authenticated user")
    void testMarkAsReadSuccess() {
        when(notificationRepository.findById(101L)).thenReturn(Optional.of(sampleNotification));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(i -> i.getArgument(0));

        notificationService.markAsRead(101L, 10L);

        assertTrue(sampleNotification.isRead());
        verify(notificationRepository, times(1)).save(sampleNotification);
    }

    @Test
    @DisplayName("Should reject markAsRead if notification belongs to another user (AccessDeniedException)")
    void testMarkAsReadCrossUserForbidden() {
        when(notificationRepository.findById(101L)).thenReturn(Optional.of(sampleNotification));

        // User ID 99 (Manager) attempts to mark employee's (ID 10) notification as read
        assertThrows(AccessDeniedException.class, () -> notificationService.markAsRead(101L, 99L));
    }

    @Test
    @DisplayName("Should mark all unread notifications as read for recipient")
    void testMarkAllAsRead() {
        Notification unread1 = new Notification(employee, "Title 1", "Msg 1", null);
        Notification unread2 = new Notification(employee, "Title 2", "Msg 2", null);

        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(notificationRepository.findByRecipientOrderByCreatedAtDesc(employee))
                .thenReturn(List.of(unread1, unread2));

        notificationService.markAllAsRead(10L);

        assertTrue(unread1.isRead());
        assertTrue(unread2.isRead());
        verify(notificationRepository, times(1)).saveAll(any());
    }
}
