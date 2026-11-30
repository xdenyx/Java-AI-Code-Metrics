package com.research.tasktracker.repository;

import com.research.tasktracker.model.TaskDependency;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TaskDependencyRepository extends JpaRepository<TaskDependency, Long> {

    List<TaskDependency> findByTaskId(Long taskId);

    Optional<TaskDependency> findByTaskIdAndBlockerId(Long taskId, Long blockerId);

    void deleteByTaskId(Long taskId);

    void deleteByBlockerId(Long blockerId);
}
