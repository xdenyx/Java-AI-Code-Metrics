package com.research.tasktracker.repository;

import com.research.tasktracker.model.RecurringTaskTemplate;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface RecurringTaskTemplateRepository extends JpaRepository<RecurringTaskTemplate, Long> {

    List<RecurringTaskTemplate> findByProjectIdOrderByIdAsc(Long projectId);

    List<RecurringTaskTemplate> findByProjectIdAndActiveOrderByIdAsc(Long projectId, boolean active);

    Optional<RecurringTaskTemplate> findByIdAndProjectId(Long id, Long projectId);

    List<RecurringTaskTemplate> findByProjectIdAndActiveTrueAndNextRunDateLessThanEqualOrderByIdAsc(
            Long projectId, LocalDate referenceDate);

    List<RecurringTaskTemplate> findByActiveTrueAndNextRunDateLessThanEqualOrderByIdAsc(LocalDate referenceDate);

    @Query("SELECT r FROM RecurringTaskTemplate r JOIN r.labels l WHERE l.id = :labelId")
    List<RecurringTaskTemplate> findByLabelId(@Param("labelId") Long labelId);
}