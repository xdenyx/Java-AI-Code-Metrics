package com.research.tasktracker.repository;

import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.ProjectInvitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProjectInvitationRepository extends JpaRepository<ProjectInvitation, Long> {

    List<ProjectInvitation> findByProjectIdOrderByIdAsc(Long projectId);

    List<ProjectInvitation> findByInviteeOrderByIdDesc(String invitee);

    List<ProjectInvitation> findByInviteeAndStatusOrderByIdDesc(String invitee, InvitationStatus status);

    boolean existsByProjectIdAndInviteeAndStatus(Long projectId, String invitee, InvitationStatus status);

    void deleteByProjectId(Long projectId);
}
