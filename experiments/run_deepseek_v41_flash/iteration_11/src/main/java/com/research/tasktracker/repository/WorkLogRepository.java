package com.research.tasktracker.repository;

import com.research.tasktracker.model.WorkLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WorkLogRepository extends JpaRepository<WorkLog, Long> {

    List<WorkLog> findByTaskIdOrderByLoggedDateDescIdDesc(Long taskId);

    @Query("select sum(w.hours) from WorkLog w where w.task.id = :taskId")
    Double sumHoursByTaskId(@Param("taskId") Long taskId);

    @Query("select sum(w.hours) from WorkLog w where w.task.project.id = :projectId")
    Double sumHoursByProjectId(@Param("projectId") Long projectId);

    void deleteByTaskId(Long taskId);
}
