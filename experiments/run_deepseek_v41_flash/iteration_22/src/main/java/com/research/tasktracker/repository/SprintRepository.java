package com.research.tasktracker.repository;

import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SprintRepository extends JpaRepository<Sprint, Long> {

    List<Sprint> findByProjectIdOrderByIdAsc(Long projectId);

    Optional<Sprint> findByProjectIdAndStatus(Long projectId, SprintStatus status);

    boolean existsByProjectIdAndStatus(Long projectId, SprintStatus status);

    Optional<Sprint> findByProjectIdAndNameIgnoreCase(Long projectId, String name);
}
