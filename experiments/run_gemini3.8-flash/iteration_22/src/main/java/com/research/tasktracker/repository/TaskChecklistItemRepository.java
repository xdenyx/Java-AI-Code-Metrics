package com.research.tasktracker.repository;

import com.research.tasktracker.model.TaskChecklistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface TaskChecklistItemRepository extends JpaRepository<TaskChecklistItem, Long> {
    List<TaskChecklistItem> findByTaskIdOrderByIdAsc(Long taskId);
    void deleteByTaskId(Long taskId);
}
