package com.research.tasktracker.repository;

import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.LabelMatchMode;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.domain.Specification;

public final class TaskSpecification {

    private TaskSpecification() {
    }

    public static Specification<Task> isNotDeleted() {
        return (root, query, cb) -> cb.and(
                cb.isNull(root.get("deletedAt")),
                cb.isNull(root.get("project").get("deletedAt"))
        );
    }

    public static Specification<Task> hasProjectId(Long projectId) {
        if (projectId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("project").get("id"), projectId);
    }

    public static Specification<Task> hasParentTaskId(Long parentTaskId) {
        if (parentTaskId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("parentTask").get("id"), parentTaskId);
    }

    public static Specification<Task> hasSprintId(Long sprintId) {
        if (sprintId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("sprint").get("id"), sprintId);
    }

    public static Specification<Task> isBacklog(Boolean backlog) {
        if (backlog == null) {
            return null;
        }
        if (Boolean.TRUE.equals(backlog)) {
            return (root, query, cb) -> cb.isNull(root.get("sprint"));
        }
        return (root, query, cb) -> cb.isNotNull(root.get("sprint"));
    }

    public static Specification<Task> hasStatus(TaskStatus status) {
        if (status == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Task> hasPriority(TaskPriority priority) {
        if (priority == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("priority"), priority);
    }

    public static Specification<Task> isOverdue(Boolean overdue, LocalDate referenceDate) {
        if (overdue == null) {
            return null;
        }
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        if (Boolean.TRUE.equals(overdue)) {
            return (root, query, cb) -> cb.and(
                    cb.isNotNull(root.get("dueDate")),
                    cb.lessThan(root.get("dueDate"), effectiveDate),
                    cb.notEqual(root.get("status"), TaskStatus.DONE),
                    cb.notEqual(root.get("status"), TaskStatus.ARCHIVED)
            );
        }
        return (root, query, cb) -> cb.or(
                cb.isNull(root.get("dueDate")),
                cb.greaterThanOrEqualTo(root.get("dueDate"), effectiveDate),
                cb.equal(root.get("status"), TaskStatus.DONE),
                cb.equal(root.get("status"), TaskStatus.ARCHIVED)
        );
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

    public static Specification<Task> hasLabelIds(List<Long> labelIds, LabelMatchMode mode) {
        if (labelIds == null || labelIds.isEmpty()) {
            return null;
        }
        Set<Long> distinctIds = new LinkedHashSet<>();
        for (Long id : labelIds) {
            if (id != null) {
                distinctIds.add(id);
            }
        }
        if (distinctIds.isEmpty()) {
            return null;
        }
        LabelMatchMode effectiveMode = mode != null ? mode : LabelMatchMode.OR;
        return (root, query, cb) -> {
            if (effectiveMode == LabelMatchMode.AND) {
                List<Predicate> predicates = new ArrayList<>();
                for (Long labelId : distinctIds) {
                    Subquery<Long> subquery = query.subquery(Long.class);
                    Root<Task> subRoot = subquery.from(Task.class);
                    Join<Task, Label> subLabels = subRoot.join("labels");
                    subquery.select(subRoot.get("id"))
                            .where(cb.and(
                                    cb.equal(subRoot.get("id"), root.get("id")),
                                    cb.equal(subLabels.get("id"), labelId)
                            ));
                    predicates.add(cb.exists(subquery));
                }
                return cb.and(predicates.toArray(new Predicate[0]));
            }
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<Task> subRoot = subquery.from(Task.class);
            Join<Task, Label> subLabels = subRoot.join("labels");
            subquery.select(subRoot.get("id"))
                    .where(cb.and(
                            cb.equal(subRoot.get("id"), root.get("id")),
                            subLabels.get("id").in(distinctIds)
                    ));
            return cb.exists(subquery);
        };
    }

    public static Specification<Task> hasLabelNames(List<String> labelNames, LabelMatchMode mode) {
        if (labelNames == null || labelNames.isEmpty()) {
            return null;
        }
        Set<String> normalizedNames = new LinkedHashSet<>();
        for (String name : labelNames) {
            if (name != null && !name.trim().isEmpty()) {
                normalizedNames.add(name.trim().toLowerCase());
            }
        }
        if (normalizedNames.isEmpty()) {
            return null;
        }
        LabelMatchMode effectiveMode = mode != null ? mode : LabelMatchMode.OR;
        return (root, query, cb) -> {
            if (effectiveMode == LabelMatchMode.AND) {
                List<Predicate> predicates = new ArrayList<>();
                for (String labelName : normalizedNames) {
                    Subquery<Long> subquery = query.subquery(Long.class);
                    Root<Task> subRoot = subquery.from(Task.class);
                    Join<Task, Label> subLabels = subRoot.join("labels");
                    subquery.select(subRoot.get("id"))
                            .where(cb.and(
                                    cb.equal(subRoot.get("id"), root.get("id")),
                                    cb.equal(cb.lower(subLabels.get("name")), labelName)
                            ));
                    predicates.add(cb.exists(subquery));
                }
                return cb.and(predicates.toArray(new Predicate[0]));
            }
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<Task> subRoot = subquery.from(Task.class);
            Join<Task, Label> subLabels = subRoot.join("labels");
            subquery.select(subRoot.get("id"))
                    .where(cb.and(
                            cb.equal(subRoot.get("id"), root.get("id")),
                            cb.lower(subLabels.get("name")).in(normalizedNames)
                    ));
            return cb.exists(subquery);
        };
    }
}