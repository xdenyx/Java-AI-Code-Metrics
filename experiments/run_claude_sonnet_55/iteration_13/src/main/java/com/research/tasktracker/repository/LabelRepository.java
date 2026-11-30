package com.research.tasktracker.repository;

import com.research.tasktracker.model.Label;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LabelRepository extends JpaRepository<Label, Long> {

    List<Label> findByProjectIdOrderByIdAsc(Long projectId);

    Optional<Label> findByProjectIdAndNameIgnoreCase(Long projectId, String name);

    void deleteByProjectId(Long projectId);
}
