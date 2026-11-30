package com.research.tasktracker.repository;

import com.research.tasktracker.model.TaskComment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    List<TaskComment> findByTaskIdOrderByCreatedAtAscIdAsc(Long taskId);

    Optional<TaskComment> findByIdAndTaskId(Long id, Long taskId);
}
