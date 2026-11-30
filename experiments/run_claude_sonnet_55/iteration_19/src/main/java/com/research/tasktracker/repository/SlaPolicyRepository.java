package com.research.tasktracker.repository;

import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.TaskPriority;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SlaPolicyRepository extends JpaRepository<SlaPolicy, Long> {

    List<SlaPolicy> findByProjectIdOrderByIdAsc(Long projectId);

    Optional<SlaPolicy> findByProjectIdAndPriority(Long projectId, TaskPriority priority);

    void deleteByProjectId(Long projectId);
}
