package com.research.tasktracker.repository;

import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import java.time.LocalDateTime;
import org.springframework.data.jpa.domain.Specification;

public final class AuditLogSpecification {

    private AuditLogSpecification() {
    }

    public static Specification<AuditLog> hasEntityType(String entityType) {
        if (entityType == null || entityType.trim().isEmpty()) {
            return null;
        }
        String normalized = entityType.trim().toLowerCase();
        return (root, query, cb) -> cb.equal(cb.lower(root.get("entityType")), normalized);
    }

    public static Specification<AuditLog> hasEntityId(Long entityId) {
        if (entityId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("entityId"), entityId);
    }

    public static Specification<AuditLog> hasAction(AuditAction action) {
        if (action == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("action"), action);
    }

    public static Specification<AuditLog> hasPrincipal(String principal) {
        if (principal == null || principal.trim().isEmpty()) {
            return null;
        }
        String normalized = principal.trim().toLowerCase();
        return (root, query, cb) -> cb.equal(cb.lower(root.get("principal")), normalized);
    }

    public static Specification<AuditLog> timestampFrom(LocalDateTime from) {
        if (from == null) {
            return null;
        }
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("timestamp"), from);
    }

    public static Specification<AuditLog> timestampTo(LocalDateTime to) {
        if (to == null) {
            return null;
        }
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("timestamp"), to);
    }
}
