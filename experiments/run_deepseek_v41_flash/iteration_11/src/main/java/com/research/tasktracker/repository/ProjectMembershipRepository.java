package com.research.tasktracker.repository;

import com.research.tasktracker.model.ProjectMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectMembershipRepository extends JpaRepository<ProjectMembership, Long> {

    List<ProjectMembership> findByProjectIdOrderByIdAsc(Long projectId);

    Optional<ProjectMembership> findByProjectIdAndUserEmail(Long projectId, String userEmail);

    boolean existsByProjectIdAndUserEmail(Long projectId, String userEmail);

    long countByProjectId(Long projectId);

    List<ProjectMembership> findByUserEmail(String userEmail);
}
