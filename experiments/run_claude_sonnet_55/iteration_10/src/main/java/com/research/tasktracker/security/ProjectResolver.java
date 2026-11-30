package com.research.tasktracker.security;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Resolves the owning project id of tasks, comments and work logs.
 */
@Component
public class ProjectResolver {

    @PersistenceContext
    private EntityManager em;

    public Long projectOfTask(Long taskId) {
        return first("select t.project.id from Task t where t.id = :id", taskId);
    }

    public Long projectOfComment(Long commentId) {
        return first("select c.task.project.id from Comment c where c.id = :id", commentId);
    }

    public Long projectOfWorkLog(Long workLogId) {
        return first("select w.task.project.id from WorkLog w where w.id = :id", workLogId);
    }

    private Long first(String jpql, Long id) {
        List<Long> found = em.createQuery(jpql, Long.class).setParameter("id", id).getResultList();
        return found.isEmpty() ? null : found.get(0);
    }
}
