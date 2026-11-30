package com.research.tasktracker.repository;

import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {

    List<ProjectMember> findByProjectIdOrderByIdAsc(Long projectId);

    Optional<ProjectMember> findByProjectIdAndUsername(Long projectId, String username);

    boolean existsByProjectId(Long projectId);

    long countByProjectIdAndRole(Long projectId, ProjectRole role);

    void deleteByProjectId(Long projectId);
}
