package com.research.tasktracker.repository;

import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByProjectId(Long projectId);

    List<Task> findByAssigneeEmail(String assigneeEmail);

    List<Task> findByStatus(TaskStatus status);
}
