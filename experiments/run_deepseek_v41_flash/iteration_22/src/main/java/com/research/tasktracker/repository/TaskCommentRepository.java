package com.research.tasktracker.repository;

import com.research.tasktracker.model.TaskComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    List<TaskComment> findByTaskIdOrderByCreatedAtAsc(Long taskId);

    @Query(value = "SELECT * FROM task_comments WHERE id = :id", nativeQuery = true)
    Optional<TaskComment> findByIdIncludingDeleted(@Param("id") Long id);

    @Query(value = "SELECT * FROM task_comments WHERE task_id = :taskId ORDER BY created_at ASC", nativeQuery = true)
    List<TaskComment> findByTaskIdIncludingDeleted(@Param("taskId") Long taskId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE task_comments SET deleted_at = NULL WHERE id = :id", nativeQuery = true)
    int restoreById(@Param("id") Long id);
}
