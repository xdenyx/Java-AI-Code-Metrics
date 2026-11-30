package com.research.tasktracker.repository;

import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    List<Task> findByProjectId(Long projectId);

    List<Task> findByAssigneeEmail(String assigneeEmail);

    List<Task> findByStatus(TaskStatus status);

    List<Task> findByPriority(TaskPriority priority);

    List<Task> findByDueDateBeforeAndStatusNot(LocalDate date, TaskStatus status);

    List<Task> findByParentTaskIdOrderByIdAsc(Long parentTaskId);

    List<Task> findByBlockersId(Long blockerId);

    List<Task> findBySprintId(Long sprintId);

    List<Task> findByLabelsId(Long labelId);

    long countByLabelsId(Long labelId);
}
