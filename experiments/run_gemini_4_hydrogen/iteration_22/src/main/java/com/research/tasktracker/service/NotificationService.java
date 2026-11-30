package com.research.tasktracker.service;

import com.research.tasktracker.dto.NotificationResponse;
import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.NotificationSpecification;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class NotificationService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = new HashSet<>(Arrays.asList(
            "id", "taskId", "projectId", "recipientEmail", "type", "read", "createdAt", "readAt"
    ));

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public NotificationResponse createNotification(
            Long taskId,
            Long projectId,
            String recipientEmail,
            NotificationType type,
            String title,
            String message) {
        if (taskId == null) {
            throw new IllegalArgumentException("taskId is required");
        }
        if (projectId == null) {
            throw new IllegalArgumentException("projectId is required");
        }
        if (type == null) {
            throw new IllegalArgumentException("Notification type is required");
        }
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Notification title is required");
        }
        if (message == null || message.trim().isEmpty()) {
            throw new IllegalArgumentException("Notification message is required");
        }
        String normalizedRecipient = (recipientEmail != null && !recipientEmail.trim().isEmpty())
                ? recipientEmail.trim()
                : null;
        Notification notification = new Notification(
                taskId,
                projectId,
                normalizedRecipient,
                type,
                title.trim(),
                message.trim()
        );
        Notification saved = notificationRepository.save(notification);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<NotificationResponse> searchNotifications(
            String recipientEmail,
            NotificationType type,
            Long taskId,
            Boolean unreadOnly,
            Pageable pageable) {
        Pageable effectivePageable = validateAndNormalizePageable(pageable);

        Specification<Notification> spec = Specification.where(NotificationSpecification.hasRecipientEmail(recipientEmail))
                .and(NotificationSpecification.hasType(type))
                .and(NotificationSpecification.hasTaskId(taskId))
                .and(NotificationSpecification.hasUnreadOnly(unreadOnly));

        Page<Notification> page = notificationRepository.findAll(spec, effectivePageable);
        return mapToPagedResponse(page);
    }

    @Transactional(readOnly = true)
    public PagedResponse<NotificationResponse> getMyNotifications(
            String userEmail,
            NotificationType type,
            Boolean unreadOnly,
            Pageable pageable) {
        if (userEmail == null || userEmail.trim().isEmpty()) {
            throw new IllegalArgumentException("User email is required");
        }
        Pageable effectivePageable = validateAndNormalizePageable(pageable);

        Specification<Notification> spec = Specification.where(NotificationSpecification.hasRecipientEmail(userEmail))
                .and(NotificationSpecification.hasType(type))
                .and(NotificationSpecification.hasUnreadOnly(unreadOnly));

        Page<Notification> page = notificationRepository.findAll(spec, effectivePageable);
        return mapToPagedResponse(page);
    }

    @Transactional(readOnly = true)
    public NotificationResponse getNotificationById(Long id, String requesterEmail, boolean isAdmin) {
        Notification notification = findById(id);
        enforceOwnershipOrAdmin(notification, requesterEmail, isAdmin);
        return mapToResponse(notification);
    }

    public NotificationResponse markAsRead(Long id, String requesterEmail, boolean isAdmin) {
        Notification notification = findById(id);
        enforceOwnershipOrAdmin(notification, requesterEmail, isAdmin);
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(LocalDateTime.now());
            notification = notificationRepository.save(notification);
        }
        return mapToResponse(notification);
    }

    private Notification findById(Long id) {
        return notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));
    }

    private void enforceOwnershipOrAdmin(Notification notification, String requesterEmail, boolean isAdmin) {
        if (isAdmin) {
            return;
        }
        if (requesterEmail == null
                || notification.getRecipientEmail() == null
                || !notification.getRecipientEmail().equalsIgnoreCase(requesterEmail.trim())) {
            throw new AccessDeniedException("Access denied");
        }
    }

    private Pageable validateAndNormalizePageable(Pageable pageable) {
        Pageable effectivePageable = pageable != null
                ? pageable
                : PageRequest.of(0, 20, Sort.by("createdAt").descending());

        if (effectivePageable.isPaged() && effectivePageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must not exceed " + MAX_PAGE_SIZE);
        }

        for (Sort.Order order : effectivePageable.getSort()) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new IllegalArgumentException("Invalid sort field: " + order.getProperty());
            }
        }
        return effectivePageable;
    }

    private PagedResponse<NotificationResponse> mapToPagedResponse(Page<Notification> page) {
        List<NotificationResponse> content = new ArrayList<>();
        for (Notification notification : page.getContent()) {
            content.add(mapToResponse(notification));
        }
        return new PagedResponse<>(
                content,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }

    private NotificationResponse mapToResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getTaskId(),
                notification.getProjectId(),
                notification.getRecipientEmail(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.isRead(),
                notification.getCreatedAt(),
                notification.getReadAt()
        );
    }
}
