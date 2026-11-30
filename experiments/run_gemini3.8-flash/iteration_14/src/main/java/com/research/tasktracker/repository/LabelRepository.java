package com.research.tasktracker.repository;

import com.research.tasktracker.model.Label;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface LabelRepository extends JpaRepository<Label, Long> {
    List<Label> findByProjectId(Long projectId);
    List<Label> findByProjectIdOrderByNameAsc(Long projectId);
    Optional<Label> findByProjectIdAndNameIgnoreCase(Long projectId, String name);
    boolean existsByProjectIdAndNameIgnoreCase(Long projectId, String name);
    boolean existsByProjectIdAndNameIgnoreCaseAndIdNot(Long projectId, String name, Long id);
}
