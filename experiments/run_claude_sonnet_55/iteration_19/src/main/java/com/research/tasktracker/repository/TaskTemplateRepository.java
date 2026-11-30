package com.research.tasktracker.repository;

import com.research.tasktracker.model.TaskTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TaskTemplateRepository extends JpaRepository<TaskTemplate, Long> {

    List<TaskTemplate> findByProjectIdOrderByIdAsc(Long projectId);

    List<TaskTemplate> findByProjectIdAndActiveTrueAndNextRunDateLessThanEqualOrderByIdAsc(
            Long projectId, LocalDate date);

    void deleteByProjectId(Long projectId);
}
