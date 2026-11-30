package com.research.tasktracker.repository;

import com.research.tasktracker.model.WorkLog;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface WorkLogRepository extends JpaRepository<WorkLog, Long> {

    List<WorkLog> findByTaskIdOrderByWorkDateDescIdDesc(Long taskId);

    Optional<WorkLog> findByIdAndTaskId(Long id, Long taskId);

    List<WorkLog> findByTaskProjectIdOrderByWorkDateDescIdDesc(Long projectId);
}
