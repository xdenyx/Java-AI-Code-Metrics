package com.research.tasktracker.repository;

import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    List<Task> findByProjectId(Long projectId);

    List<Task> findByParentId(Long parentId);

    List<Task> findBySprintId(Long sprintId);

    List<Task> findByProjectIdAndSprintIdIsNull(Long projectId);

    List<Task> findByProjectIdAndDueDateBeforeAndStatusNotOrderByDueDateAscIdAsc(
            Long projectId, LocalDate date, TaskStatus status);

    @Query("select sum(t.estimatedHours) from Task t where t.project.id = :projectId")
    Double sumEstimatedHoursByProject(@Param("projectId") Long projectId);
}
