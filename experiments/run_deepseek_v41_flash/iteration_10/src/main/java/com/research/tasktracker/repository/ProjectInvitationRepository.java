package com.research.tasktracker.repository;

import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.ProjectInvitation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjectInvitationRepository extends JpaRepository<ProjectInvitation, Long> {

    List<ProjectInvitation> findByProjectIdOrderByIdDesc(Long projectId);

    List<ProjectInvitation> findByInviteeEmailOrderByIdDesc(String inviteeEmail);

    List<ProjectInvitation> findByInviteeEmailAndStatusOrderByIdDesc(String inviteeEmail, InvitationStatus status);

    boolean existsByProjectIdAndInviteeEmailAndStatus(Long projectId, String inviteeEmail, InvitationStatus status);
}
