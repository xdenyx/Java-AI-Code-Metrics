package com.research.tasktracker.service;

import com.research.tasktracker.dto.NotificationResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getNotifications(String recipientEmail, boolean unreadOnly) {
        List<Notification> notifications;
        if (unreadOnly) {
            notifications = notificationRepository.findByRecipientEmailAndReadFalseOrderByCreatedAtDesc(recipientEmail);
        } else {
            notifications = notificationRepository.findByRecipientEmailOrderByCreatedAtDesc(recipientEmail);
        }
        List<NotificationResponse> responses = new ArrayList<NotificationResponse>();
        for (Notification n : notifications) {
            responses.add(mapToResponse(n));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getAllNotifications() {
        List<Notification> notifications = notificationRepository.findAll();
        List<NotificationResponse> responses = new ArrayList<NotificationResponse>();
        for (Notification n : notifications) {
            responses.add(mapToResponse(n));
        }
        return responses;
    }

    public NotificationResponse markAsRead(Long id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));
        notification.setRead(true);
        Notification saved = notificationRepository.save(notification);
        return mapToResponse(saved);
    }

    public NotificationResponse mapToResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getRecipientEmail(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getType(),
                notification.isRead(),
                notification.getRelatedTaskId(),
                notification.getCreatedAt()
        );
    }
}
