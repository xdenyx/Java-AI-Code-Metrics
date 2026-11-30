package com.research.tasktracker.repository;

import com.research.tasktracker.model.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByTaskIdOrderByIdAsc(Long taskId);

    long countByTaskId(Long taskId);

    @Query("select sum(a.sizeBytes) from Attachment a where a.task.project.id = :projectId")
    Long sumSizeByProject(@Param("projectId") Long projectId);

    @Query("select count(a) from Attachment a where a.task.project.id = :projectId")
    long countByProject(@Param("projectId") Long projectId);
}
