package com.research.tasktracker.repository;

import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import java.time.LocalDate;
import org.springframework.data.jpa.domain.Specification;

public final class TaskSpecification {

    private TaskSpecification() {
    }

    public static Specification<Task> hasProjectId(Long projectId) {
        if (projectId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("project").get("id"), projectId);
    }

    public static Specification<Task> hasStatus(TaskStatus status) {
        if (status == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Task> dueDateFrom(LocalDate dueDateFrom) {
        if (dueDateFrom == null) {
            return null;
        }
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("dueDate"), dueDateFrom);
    }

    public static Specification<Task> dueDateTo(LocalDate dueDateTo) {
        if (dueDateTo == null) {
            return null;
        }
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("dueDate"), dueDateTo);
    }

    public static Specification<Task> keywordContains(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return null;
        }
        String escaped = keyword.trim().toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        String pattern = "%" + escaped + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), pattern, '\\'),
                cb.and(
                        cb.isNotNull(root.get("description")),
                        cb.like(cb.lower(root.get("description")), pattern, '\\')
                )
        );
    }

    public static Specification<Task> hasAssigneeEmail(String assigneeEmail) {
        if (assigneeEmail == null || assigneeEmail.trim().isEmpty()) {
            return null;
        }
        String normalized = assigneeEmail.trim().toLowerCase();
        return (root, query, cb) -> cb.and(
                cb.isNotNull(root.get("assigneeEmail")),
                cb.equal(cb.lower(root.get("assigneeEmail")), normalized)
        );
    }
}
