package com.example.leaveflow.service;

import com.example.leaveflow.entity.Notification;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.exception.ResourceNotFoundException;
import com.example.leaveflow.repository.NotificationRepository;
import com.example.leaveflow.repository.UserRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Notification sendNotification(User recipient, String title, String message, String linkUrl) {
        Notification notification = new Notification(recipient, title, message, linkUrl);
        Notification saved = notificationRepository.save(notification);
        log.info("NOTIFICATION sent to {}: {} - {}", recipient.getEmail(), title, message);
        return saved;
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return userRepository.findById(userId)
                .map(notificationRepository::countByRecipientAndIsReadFalse)
                .orElse(0L);
    }

    @Transactional(readOnly = true)
    public Page<Notification> getUserNotifications(Long userId, Pageable pageable) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));
        return notificationRepository.findByRecipientOrderByCreatedAtDesc(user, pageable);
    }

    @Transactional(readOnly = true)
    public List<Notification> getRecentUnreadNotifications(Long userId) {
        return userRepository.findById(userId)
                .map(notificationRepository::findTop5ByRecipientAndIsReadFalseOrderByCreatedAtDesc)
                .orElse(List.of());
    }

    @Transactional
    public void markAsRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with ID: " + notificationId));

        if (!notification.getRecipient().getId().equals(userId)) {
            throw new AccessDeniedException("You are not authorized to modify another user's notifications.");
        }

        notification.setRead(true);
        notificationRepository.save(notification);
    }

    @Transactional
    public void markAllAsRead(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));

        List<Notification> unread = notificationRepository.findByRecipientOrderByCreatedAtDesc(user);
        for (Notification n : unread) {
            if (!n.isRead()) {
                n.setRead(true);
            }
        }
        notificationRepository.saveAll(unread);
    }
}
