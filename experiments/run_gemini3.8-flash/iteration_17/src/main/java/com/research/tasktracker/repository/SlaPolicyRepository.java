package com.research.tasktracker.repository;

import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.TaskPriority;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface SlaPolicyRepository extends JpaRepository<SlaPolicy, Long> {
    List<SlaPolicy> findByProjectId(Long projectId);
    Optional<SlaPolicy> findByProjectIdAndPriority(Long projectId, TaskPriority priority);
    boolean existsByProjectIdAndPriority(Long projectId, TaskPriority priority);
    boolean existsByProjectIdAndPriorityAndIdNot(Long projectId, TaskPriority priority, Long id);
    void deleteByProjectId(Long projectId);
}
