package com.research.tasktracker.repository;

import com.research.tasktracker.model.TaskComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {
    @Query("SELECT c FROM TaskComment c WHERE c.task.id = :taskId AND c.deletedAt IS NULL")
    List<TaskComment> findByTaskId(@Param("taskId") Long taskId);

    @Query("SELECT c FROM TaskComment c WHERE c.id = :id AND c.deletedAt IS NULL")
    Optional<TaskComment> findActiveById(@Param("id") Long id);
}
