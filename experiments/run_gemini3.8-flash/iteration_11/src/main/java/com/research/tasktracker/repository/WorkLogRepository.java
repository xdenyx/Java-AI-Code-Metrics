package com.research.tasktracker.repository;

import com.research.tasktracker.model.WorkLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface WorkLogRepository extends JpaRepository<WorkLog, Long> {
    List<WorkLog> findByTaskIdOrderByWorkDateDescCreatedAtDesc(Long taskId);
    List<WorkLog> findByTaskIdOrderByWorkDateAsc(Long taskId);
    void deleteByTaskId(Long taskId);
}
