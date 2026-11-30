package com.research.tasktracker.repository;

import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import org.springframework.data.jpa.domain.Specification;

public final class NotificationSpecification {

    private NotificationSpecification() {
    }

    public static Specification<Notification> hasRecipientEmail(String recipientEmail) {
        if (recipientEmail == null || recipientEmail.trim().isEmpty()) {
            return null;
        }
        String normalized = recipientEmail.trim().toLowerCase();
        return (root, query, cb) -> cb.and(
                cb.isNotNull(root.get("recipientEmail")),
                cb.equal(cb.lower(root.get("recipientEmail")), normalized)
        );
    }

    public static Specification<Notification> hasType(NotificationType type) {
        if (type == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("type"), type);
    }

    public static Specification<Notification> hasTaskId(Long taskId) {
        if (taskId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("taskId"), taskId);
    }

    public static Specification<Notification> hasUnreadOnly(Boolean unreadOnly) {
        if (unreadOnly == null) {
            return null;
        }
        if (Boolean.TRUE.equals(unreadOnly)) {
            return (root, query, cb) -> cb.isFalse(root.get("read"));
        }
        return (root, query, cb) -> cb.isTrue(root.get("read"));
    }
}
