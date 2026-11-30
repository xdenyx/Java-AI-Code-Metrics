package com.research.tasktracker.repository;

import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SprintRepository extends JpaRepository<Sprint, Long> {
    List<Sprint> findByProjectId(Long projectId);
    List<Sprint> findByProjectIdAndStatus(Long projectId, SprintStatus status);
    List<Sprint> findByProjectIdOrderByCreatedAtDesc(Long projectId);
}
