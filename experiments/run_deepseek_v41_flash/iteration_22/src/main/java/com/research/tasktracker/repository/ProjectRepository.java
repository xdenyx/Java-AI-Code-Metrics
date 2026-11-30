package com.research.tasktracker.repository;

import com.research.tasktracker.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    List<Project> findByNameContainingIgnoreCase(String name);

    Optional<Project> findFirstByNameIgnoreCase(String name);

    @Query(value = "SELECT * FROM projects WHERE id = :id", nativeQuery = true)
    Optional<Project> findByIdIncludingDeleted(@Param("id") Long id);

    @Query(value = "SELECT * FROM projects", nativeQuery = true)
    List<Project> findAllIncludingDeleted();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE projects SET deleted_at = NULL WHERE id = :id", nativeQuery = true)
    int restoreById(@Param("id") Long id);
}
