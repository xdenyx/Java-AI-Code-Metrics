package com.research.tasktracker.repository;

import com.research.tasktracker.model.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByTaskIdOrderByIdAsc(Long taskId);

    List<Attachment> findByProjectIdOrderByIdAsc(Long projectId);

    long countByTaskId(Long taskId);

    @Query("select coalesce(sum(a.sizeBytes), 0) from Attachment a where a.projectId = :projectId")
    Long sumSizeBytesByProjectId(@Param("projectId") Long projectId);
}
