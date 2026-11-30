package com.research.tasktracker.repository;

import com.research.tasktracker.model.TaskAttachment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TaskAttachmentRepository extends JpaRepository<TaskAttachment, Long> {

    List<TaskAttachment> findByTaskIdOrderByUploadedAtDescIdDesc(Long taskId);

    Optional<TaskAttachment> findByIdAndTaskId(Long id, Long taskId);

    long countByTaskId(Long taskId);

    List<TaskAttachment> findByTaskProjectIdOrderByUploadedAtDescIdDesc(Long projectId);

    long countByTaskProjectId(Long projectId);

    @Query("SELECT COALESCE(SUM(a.size), 0L) FROM TaskAttachment a WHERE a.task.project.id = :projectId")
    Long sumSizeByProjectId(@Param("projectId") Long projectId);
}
