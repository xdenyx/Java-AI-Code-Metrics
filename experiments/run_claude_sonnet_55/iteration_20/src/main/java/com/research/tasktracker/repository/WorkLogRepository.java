package com.research.tasktracker.repository;

import com.research.tasktracker.model.WorkLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface WorkLogRepository extends JpaRepository<WorkLog, Long> {

    List<WorkLog> findByTaskIdOrderByWorkDateAscIdAsc(Long taskId);

    @Query("select sum(w.hours) from WorkLog w where w.task.id = :taskId")
    Double sumHoursByTask(@Param("taskId") Long taskId);

    @Query("select sum(w.hours) from WorkLog w where w.task.project.id = :projectId")
    Double sumHoursByProject(@Param("projectId") Long projectId);
}
