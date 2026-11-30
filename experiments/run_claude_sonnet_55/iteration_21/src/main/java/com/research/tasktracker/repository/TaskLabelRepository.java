package com.research.tasktracker.repository;

import com.research.tasktracker.model.TaskLabel;
import com.research.tasktracker.model.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TaskLabelRepository extends JpaRepository<TaskLabel, Long> {

    List<TaskLabel> findByTaskIdOrderByIdAsc(Long taskId);

    boolean existsByTaskIdAndLabelId(Long taskId, Long labelId);

    Optional<TaskLabel> findByTaskIdAndLabelId(Long taskId, Long labelId);

    void deleteByTaskId(Long taskId);

    void deleteByLabelId(Long labelId);

    @Query("select distinct tl.taskId from TaskLabel tl where tl.labelId in :ids")
    List<Long> findTaskIdsWithAnyLabel(@Param("ids") Collection<Long> ids);

    @Query("select tl.taskId from TaskLabel tl where tl.labelId in :ids "
            + "group by tl.taskId having count(distinct tl.labelId) = :n")
    List<Long> findTaskIdsWithAllLabels(@Param("ids") Collection<Long> ids, @Param("n") long n);

    @Query("select tl.labelId, count(tl) from TaskLabel tl where tl.labelId in :ids group by tl.labelId")
    List<Object[]> countByLabel(@Param("ids") Collection<Long> ids);

    @Query("select tl.labelId, count(tl) from TaskLabel tl, Task t where t.id = tl.taskId "
            + "and t.status <> :status and tl.labelId in :ids group by tl.labelId")
    List<Object[]> countOpenByLabel(@Param("ids") Collection<Long> ids,
                                    @Param("status") TaskStatus status);
}
