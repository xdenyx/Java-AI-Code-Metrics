package com.research.tasktracker.repository;

import com.research.tasktracker.model.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, Long> {
    List<Attachment> findByTaskIdOrderByCreatedAtAsc(Long taskId);
    List<Attachment> findByTaskIdOrderByCreatedAtDesc(Long taskId);
    long countByTaskId(Long taskId);

    @Query("SELECT COALESCE(SUM(a.size), 0) FROM Attachment a WHERE a.task.project.id = :projectId")
    Long getTotalStorageByProjectId(@Param("projectId") Long projectId);

    @Query("SELECT a FROM Attachment a WHERE a.task.project.id = :projectId ORDER BY a.createdAt DESC")
    List<Attachment> findByProjectId(@Param("projectId") Long projectId);

    void deleteByTaskId(Long taskId);
}
