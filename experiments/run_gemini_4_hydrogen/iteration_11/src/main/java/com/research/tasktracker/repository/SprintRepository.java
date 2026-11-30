package com.research.tasktracker.repository;

import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SprintRepository extends JpaRepository<Sprint, Long> {

    List<Sprint> findByProjectIdOrderByStartDateAscIdAsc(Long projectId);

    List<Sprint> findByProjectIdAndStatusOrderByStartDateAscIdAsc(Long projectId, SprintStatus status);

    boolean existsByProjectIdAndStatusAndIdNot(Long projectId, SprintStatus status, Long id);
}