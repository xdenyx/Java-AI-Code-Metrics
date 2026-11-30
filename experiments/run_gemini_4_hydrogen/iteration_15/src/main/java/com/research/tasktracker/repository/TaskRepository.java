package com.research.tasktracker.repository;

import com.research.tasktracker.model.Task;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    List<Task> findByProjectId(Long projectId);

    List<Task> findByParentTaskIdOrderByIdAsc(Long parentTaskId);

    List<Task> findBySprintIdOrderByIdAsc(Long sprintId);

    List<Task> findByProjectIdAndSprintIsNullOrderByIdAsc(Long projectId);

    @Query("SELECT t FROM Task t JOIN t.blockedBy b WHERE b.id = :blockerId")
    List<Task> findTasksBlockedBy(@Param("blockerId") Long blockerId);
}