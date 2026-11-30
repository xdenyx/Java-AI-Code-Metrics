package com.research.tasktracker.service;

import com.research.tasktracker.dto.NotificationResponse;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(String email, boolean unreadOnly) {
        if (email == null || email.trim().isEmpty() || !email.contains("@")) {
            throw new InvalidRequestException("A valid email is required");
        }
        return query(email.trim(), unreadOnly);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listForUser(String username, boolean unreadOnly) {
        if (username == null || username.trim().isEmpty()) {
            throw new InvalidRequestException("A username is required");
        }
        return query(username.trim(), unreadOnly);
    }

    private List<NotificationResponse> query(String recipient, boolean unreadOnly) {
        List<Notification> found = unreadOnly
                ? notificationRepository.findByRecipientAndReadFalseOrderByCreatedAtDescIdDesc(recipient)
                : notificationRepository.findByRecipientOrderByCreatedAtDescIdDesc(recipient);
        List<NotificationResponse> result = new ArrayList<>();
        for (Notification n : found) {
            result.add(toResponse(n));
        }
        return result;
    }

    @Transactional
    public NotificationResponse markRead(Long id) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id " + id));
        n.setRead(true);
        return toResponse(notificationRepository.save(n));
    }

    private NotificationResponse toResponse(Notification n) {
        NotificationResponse r = new NotificationResponse();
        r.setId(n.getId());
        r.setRecipient(n.getRecipient());
        r.setType(n.getType().name());
        r.setMessage(n.getMessage());
        r.setTaskId(n.getTaskId());
        r.setCreatedAt(n.getCreatedAt());
        r.setRead(n.isRead());
        return r;
    }
}
