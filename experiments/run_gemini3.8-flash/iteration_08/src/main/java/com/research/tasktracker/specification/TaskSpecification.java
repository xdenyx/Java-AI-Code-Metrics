package com.research.tasktracker.specification;

import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import jakarta.persistence.criteria.Predicate;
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
        return filterTasks(projectId, status, null, dueDateFrom, dueDateTo, keyword, assigneeEmail, null);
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
            } else if (Boolean.FALSE.equals(overdue)) {
                Predicate nullDue = cb.isNull(root.get("dueDate"));
                Predicate futureDue = cb.greaterThanOrEqualTo(root.get("dueDate"), LocalDate.now());
                Predicate isDone = cb.equal(root.get("status"), TaskStatus.DONE);
                predicates.add(cb.or(nullDue, futureDue, isDone));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
