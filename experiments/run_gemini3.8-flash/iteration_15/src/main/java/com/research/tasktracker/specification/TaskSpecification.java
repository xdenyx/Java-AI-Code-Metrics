package com.research.tasktracker.specification;

import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TaskSpecification {

    private TaskSpecification() {
    }

    public static Specification<Task> filterTasks(
            Long projectId,
            TaskStatus status,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            String assigneeEmail) {
        return filterTasks(projectId, status, null, dueDateFrom, dueDateTo, keyword, assigneeEmail, null, null, null, "OR");
    }

    public static Specification<Task> filterTasks(
            Long projectId,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            String assigneeEmail,
            Boolean overdue) {
        return filterTasks(projectId, status, priority, dueDateFrom, dueDateTo, keyword, assigneeEmail, overdue, null, null, "OR");
    }

    public static Specification<Task> filterTasks(
            Long projectId,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            String assigneeEmail,
            Boolean overdue,
            List<Long> labelIds,
            List<String> labelNames,
            String labelMode) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<Predicate>();

            if (projectId != null) {
                predicates.add(cb.equal(root.get("project").get("id"), projectId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (dueDateFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("dueDate"), dueDateFrom));
            }
            if (dueDateTo != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("dueDate"), dueDateTo));
            }
            if (keyword != null && !keyword.trim().isEmpty()) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                Predicate titlePredicate = cb.like(cb.lower(root.get("title")), pattern);
                Predicate descPredicate = cb.and(
                        cb.isNotNull(root.get("description")),
                        cb.like(cb.lower(root.get("description")), pattern)
                );
                predicates.add(cb.or(titlePredicate, descPredicate));
            }
            if (assigneeEmail != null && !assigneeEmail.trim().isEmpty()) {
                predicates.add(cb.equal(cb.lower(root.get("assigneeEmail")), assigneeEmail.trim().toLowerCase()));
            }
            if (Boolean.TRUE.equals(overdue)) {
                predicates.add(cb.isNotNull(root.get("dueDate")));
                predicates.add(cb.lessThan(root.get("dueDate"), LocalDate.now()));
                predicates.add(cb.notEqual(root.get("status"), TaskStatus.DONE));
                predicates.add(cb.notEqual(root.get("status"), TaskStatus.ARCHIVED));
            } else if (Boolean.FALSE.equals(overdue)) {
                Predicate nullDue = cb.isNull(root.get("dueDate"));
                Predicate futureDue = cb.greaterThanOrEqualTo(root.get("dueDate"), LocalDate.now());
                Predicate isDone = cb.equal(root.get("status"), TaskStatus.DONE);
                Predicate isArchived = cb.equal(root.get("status"), TaskStatus.ARCHIVED);
                predicates.add(cb.or(nullDue, futureDue, isDone, isArchived));
            }

            boolean isAnd = "AND".equalsIgnoreCase(labelMode);

            List<String> cleanedNames = new ArrayList<String>();
            if (labelNames != null) {
                for (String ln : labelNames) {
                    if (ln != null) {
                        for (String part : ln.split(",")) {
                            String trimmed = part.trim();
                            if (!trimmed.isEmpty()) {
                                cleanedNames.add(trimmed.toLowerCase());
                            }
                        }
                    }
                }
            }

            List<Long> cleanedIds = new ArrayList<Long>();
            if (labelIds != null) {
                for (Long lid : labelIds) {
                    if (lid != null) {
                        cleanedIds.add(lid);
                    }
                }
            }

            if (!cleanedIds.isEmpty() && !cleanedNames.isEmpty()) {
                if (isAnd) {
                    for (Long lid : cleanedIds) {
                        Subquery<Long> subquery = query.subquery(Long.class);
                        Root<Task> subRoot = subquery.from(Task.class);
                        Join<Task, Label> labelJoin = subRoot.join("labels");
                        subquery.select(subRoot.get("id")).where(cb.and(
                                cb.equal(subRoot.get("id"), root.get("id")),
                                cb.equal(labelJoin.get("id"), lid)
                        ));
                        predicates.add(cb.exists(subquery));
                    }
                    for (String name : cleanedNames) {
                        Subquery<Long> subquery = query.subquery(Long.class);
                        Root<Task> subRoot = subquery.from(Task.class);
                        Join<Task, Label> labelJoin = subRoot.join("labels");
                        subquery.select(subRoot.get("id")).where(cb.and(
                                cb.equal(subRoot.get("id"), root.get("id")),
                                cb.equal(cb.lower(labelJoin.get("name")), name)
                        ));
                        predicates.add(cb.exists(subquery));
                    }
                } else {
                    Subquery<Long> subquery = query.subquery(Long.class);
                    Root<Task> subRoot = subquery.from(Task.class);
                    Join<Task, Label> labelJoin = subRoot.join("labels");
                    subquery.select(subRoot.get("id")).where(cb.and(
                            cb.equal(subRoot.get("id"), root.get("id")),
                            cb.or(
                                    labelJoin.get("id").in(cleanedIds),
                                    cb.lower(labelJoin.get("name")).in(cleanedNames)
                            )
                    ));
                    predicates.add(cb.exists(subquery));
                }
            } else if (!cleanedIds.isEmpty()) {
                if (isAnd) {
                    for (Long lid : cleanedIds) {
                        Subquery<Long> subquery = query.subquery(Long.class);
                        Root<Task> subRoot = subquery.from(Task.class);
                        Join<Task, Label> labelJoin = subRoot.join("labels");
                        subquery.select(subRoot.get("id")).where(cb.and(
                                cb.equal(subRoot.get("id"), root.get("id")),
                                cb.equal(labelJoin.get("id"), lid)
                        ));
                        predicates.add(cb.exists(subquery));
                    }
                } else {
                    Subquery<Long> subquery = query.subquery(Long.class);
                    Root<Task> subRoot = subquery.from(Task.class);
                    Join<Task, Label> labelJoin = subRoot.join("labels");
                    subquery.select(subRoot.get("id")).where(cb.and(
                            cb.equal(subRoot.get("id"), root.get("id")),
                            labelJoin.get("id").in(cleanedIds)
                    ));
                    predicates.add(cb.exists(subquery));
                }
            } else if (!cleanedNames.isEmpty()) {
                if (isAnd) {
                    for (String name : cleanedNames) {
                        Subquery<Long> subquery = query.subquery(Long.class);
                        Root<Task> subRoot = subquery.from(Task.class);
                        Join<Task, Label> labelJoin = subRoot.join("labels");
                        subquery.select(subRoot.get("id")).where(cb.and(
                                cb.equal(subRoot.get("id"), root.get("id")),
                                cb.equal(cb.lower(labelJoin.get("name")), name)
                        ));
                        predicates.add(cb.exists(subquery));
                    }
                } else {
                    Subquery<Long> subquery = query.subquery(Long.class);
                    Root<Task> subRoot = subquery.from(Task.class);
                    Join<Task, Label> labelJoin = subRoot.join("labels");
                    subquery.select(subRoot.get("id")).where(cb.and(
                            cb.equal(subRoot.get("id"), root.get("id")),
                            cb.lower(labelJoin.get("name")).in(cleanedNames)
                    ));
                    predicates.add(cb.exists(subquery));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
