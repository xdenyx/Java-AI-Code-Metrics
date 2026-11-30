package com.research.tasktracker.repository;

import com.research.tasktracker.model.RecurringTaskTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface RecurringTaskTemplateRepository extends JpaRepository<RecurringTaskTemplate, Long> {
    List<RecurringTaskTemplate> findByProjectId(Long projectId);
    List<RecurringTaskTemplate> findByProjectIdAndActive(Long projectId, boolean active);
    List<RecurringTaskTemplate> findByActiveTrueAndNextRunDateLessThanEqual(LocalDate date);
    List<RecurringTaskTemplate> findByProjectIdAndActiveTrueAndNextRunDateLessThanEqual(Long projectId, LocalDate date);
}
