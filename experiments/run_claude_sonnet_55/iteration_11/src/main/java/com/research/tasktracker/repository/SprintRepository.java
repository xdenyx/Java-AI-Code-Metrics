package com.research.tasktracker.repository;

import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SprintRepository extends JpaRepository<Sprint, Long> {

    List<Sprint> findByProjectIdOrderByIdAsc(Long projectId);

    boolean existsByProjectIdAndStatus(Long projectId, SprintStatus status);

    void deleteByProjectId(Long projectId);
}
