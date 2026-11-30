package com.research.tasktracker.repository;

import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.ProjectMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {
    List<ProjectMember> findByProjectId(Long projectId);
    List<ProjectMember> findByUserEmail(String userEmail);
    Optional<ProjectMember> findByProjectIdAndUserEmail(Long projectId, String userEmail);
    boolean existsByProjectIdAndUserEmailAndStatus(Long projectId, String userEmail, InvitationStatus status);
}
