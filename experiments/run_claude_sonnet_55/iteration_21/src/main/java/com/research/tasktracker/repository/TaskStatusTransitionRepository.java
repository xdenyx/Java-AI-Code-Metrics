package com.research.tasktracker.repository;

import com.research.tasktracker.model.TaskStatusTransition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaskStatusTransitionRepository extends JpaRepository<TaskStatusTransition, Long> {

    List<TaskStatusTransition> findByTaskIdOrderByIdAsc(Long taskId);
}
