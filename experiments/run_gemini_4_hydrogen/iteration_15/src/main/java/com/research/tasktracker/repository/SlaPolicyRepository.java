package com.research.tasktracker.repository;

import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.TaskPriority;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SlaPolicyRepository extends JpaRepository<SlaPolicy, Long> {

    List<SlaPolicy> findByProjectIdOrderByPriorityAscIdAsc(Long projectId);

    Optional<SlaPolicy> findByProjectIdAndPriority(Long projectId, TaskPriority priority);

    Optional<SlaPolicy> findByIdAndProjectId(Long id, Long projectId);

    boolean existsByProjectIdAndPriority(Long projectId, TaskPriority priority);

    boolean existsByProjectIdAndPriorityAndIdNot(Long projectId, TaskPriority priority, Long id);
}
