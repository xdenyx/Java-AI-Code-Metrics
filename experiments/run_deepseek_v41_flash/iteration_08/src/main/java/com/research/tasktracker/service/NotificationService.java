package com.research.tasktracker.service;

import com.research.tasktracker.dto.NotificationResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.mapper.DtoMapper;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class NotificationService {

    public static final String DEFAULT_RECIPIENT = "system";

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public NotificationResponse store(NotificationType type, String recipient, String message, Long taskId) {
        Notification notification = new Notification();
        notification.setType(type);
        notification.setRecipient(recipient == null || recipient.trim().isEmpty() ? DEFAULT_RECIPIENT : recipient);
        notification.setMessage(message);
        notification.setTaskId(taskId);
        notification.setCreatedAt(LocalDateTime.now());
        notification.setRead(false);
        Notification saved = notificationRepository.save(notification);
        return DtoMapper.toNotificationResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> find(String recipient, NotificationType type) {
        boolean hasRecipient = recipient != null && !recipient.trim().isEmpty();
        List<Notification> notifications;
        if (hasRecipient && type != null) {
            notifications = notificationRepository
                    .findByRecipientAndTypeOrderByCreatedAtDesc(recipient.trim(), type);
        } else if (hasRecipient) {
            notifications = notificationRepository.findByRecipientOrderByCreatedAtDesc(recipient.trim());
        } else if (type != null) {
            notifications = notificationRepository.findByTypeOrderByCreatedAtDesc(type);
        } else {
            notifications = notificationRepository.findAllByOrderByCreatedAtDesc();
        }
        return DtoMapper.toNotificationResponses(notifications);
    }

    @Transactional(readOnly = true)
    public NotificationResponse findById(Long id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));
        return DtoMapper.toNotificationResponse(notification);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> findByTask(Long taskId) {
        return DtoMapper.toNotificationResponses(notificationRepository.findByTaskId(taskId));
    }
}
