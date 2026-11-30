package com.research.tasktracker.repository;

import com.research.tasktracker.model.SlaBreach;
import com.research.tasktracker.model.SlaBreachType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SlaBreachRepository extends JpaRepository<SlaBreach, Long> {

    List<SlaBreach> findByProjectIdOrderByIdDesc(Long projectId);

    List<SlaBreach> findByTaskIdOrderByIdDesc(Long taskId);

    boolean existsByTaskIdAndBreachType(Long taskId, SlaBreachType breachType);
}
