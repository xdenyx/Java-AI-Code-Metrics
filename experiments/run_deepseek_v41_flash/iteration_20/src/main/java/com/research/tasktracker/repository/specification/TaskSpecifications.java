package com.research.tasktracker.repository.specification;

import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class TaskSpecifications {

    private TaskSpecifications() {
    }

    public static Specification<Task> hasStatus(TaskStatus status) {
        return (root, query, criteriaBuilder) ->
                status == null ? null : criteriaBuilder.equal(root.get("status"), status);
    }

    public static Specification<Task> dueDateFrom(LocalDate from) {
        return (root, query, criteriaBuilder) ->
                from == null ? null : criteriaBuilder.greaterThanOrEqualTo(root.get("dueDate"), from);
    }

    public static Specification<Task> dueDateTo(LocalDate to) {
        return (root, query, criteriaBuilder) ->
                to == null ? null : criteriaBuilder.lessThanOrEqualTo(root.get("dueDate"), to);
    }

    public static Specification<Task> keywordMatches(String keyword) {
        return (root, query, criteriaBuilder) -> {
            if (keyword == null || keyword.trim().isEmpty()) {
                return null;
            }
            String pattern = "%" + keyword.trim().toLowerCase() + "%";
            Predicate titleMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("title")), pattern);
            Predicate descriptionMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("description")), pattern);
            return criteriaBuilder.or(titleMatch, descriptionMatch);
        };
    }

    public static Specification<Task> hasAnyLabel(Collection<Long> labelIds) {
        return (root, query, criteriaBuilder) -> {
            if (labelIds == null || labelIds.isEmpty()) {
                return null;
            }
            query.distinct(true);
            return root.join("labels").get("id").in(labelIds);
        };
    }

    public static Specification<Task> hasAllLabels(Collection<Long> labelIds) {
        return (root, query, criteriaBuilder) -> {
            if (labelIds == null || labelIds.isEmpty()) {
                return null;
            }
            query.distinct(true);
            List<Predicate> predicates = new ArrayList<>();
            for (Long labelId : labelIds) {
                Subquery<Long> subquery = query.subquery(Long.class);
                Root<Task> subRoot = subquery.from(Task.class);
                Join<Task, Label> labelsJoin = subRoot.join("labels");
                subquery.select(subRoot.get("id"))
                        .where(criteriaBuilder.equal(labelsJoin.get("id"), labelId));
                predicates.add(criteriaBuilder.in(root.get("id")).value(subquery));
            }
            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
