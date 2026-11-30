package com.research.tasktracker.service;

import com.research.tasktracker.dto.InvitationRequest;
import com.research.tasktracker.dto.InvitationResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectInvitation;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.repository.ProjectInvitationRepository;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class InvitationService {

    private final ProjectInvitationRepository invitationRepository;
    private final ProjectMembershipRepository membershipRepository;
    private final ProjectRepository projectRepository;

    public InvitationService(ProjectInvitationRepository invitationRepository,
                             ProjectMembershipRepository membershipRepository,
                             ProjectRepository projectRepository) {
        this.invitationRepository = invitationRepository;
        this.membershipRepository = membershipRepository;
        this.projectRepository = projectRepository;
    }

    public InvitationResponse invite(Long projectId, InvitationRequest request) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        String inviter = requireUser();
        ProjectMembership inviterMembership =
                membershipRepository.findByProjectIdAndUserEmail(projectId, inviter).orElse(null);
        if (inviterMembership == null) {
            throw new ForbiddenOperationException("Only project members may invite other users");
        }
        if (inviterMembership.getRole() == ProjectRole.CONTRIBUTOR) {
            throw new ForbiddenOperationException("Contributors are not allowed to invite members");
        }

        ProjectRole role = request.getRole() == null ? ProjectRole.CONTRIBUTOR : request.getRole();
        if (role == ProjectRole.OWNER) {
            throw new IllegalArgumentException("Invitations cannot assign the OWNER role");
        }
        if (role == ProjectRole.MAINTAINER && inviterMembership.getRole() != ProjectRole.OWNER) {
            throw new ForbiddenOperationException("Only a project OWNER may invite a MAINTAINER");
        }

        String inviteeEmail = request.getInviteeEmail();
        if (inviteeEmail != null && inviteeEmail.equalsIgnoreCase(inviter)) {
            throw new IllegalArgumentException("You cannot invite yourself");
        }
        if (membershipRepository.existsByProjectIdAndUserEmail(projectId, inviteeEmail)) {
            throw new IllegalArgumentException("User is already a member of this project");
        }
        if (invitationRepository.existsByProjectIdAndInviteeEmailAndStatus(
                projectId, inviteeEmail, InvitationStatus.PENDING)) {
            throw new IllegalArgumentException("A pending invitation already exists for this user");
        }

        ProjectInvitation invitation = new ProjectInvitation();
        invitation.setProject(project);
        invitation.setInviteeEmail(inviteeEmail);
        invitation.setInviterEmail(inviter);
        invitation.setRole(role);
        invitation.setStatus(InvitationStatus.PENDING);
        invitation.setCreatedAt(LocalDateTime.now());
        ProjectInvitation saved = invitationRepository.save(invitation);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> listForProject(Long projectId) {
        List<ProjectInvitation> invitations = invitationRepository.findByProjectIdOrderByIdDesc(projectId);
        List<InvitationResponse> responses = new ArrayList<>();
        for (ProjectInvitation invitation : invitations) {
            responses.add(toResponse(invitation));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> listMine() {
        String user = requireUser();
        List<ProjectInvitation> invitations = invitationRepository.findByInviteeEmailOrderByIdDesc(user);
        List<InvitationResponse> responses = new ArrayList<>();
        for (ProjectInvitation invitation : invitations) {
            responses.add(toResponse(invitation));
        }
        return responses;
    }

    public InvitationResponse accept(Long invitationId) {
        ProjectInvitation invitation = getOrThrow(invitationId);
        String current = requireUser();
        if (!current.equals(invitation.getInviteeEmail())) {
            throw new ForbiddenOperationException("Only the invitee may respond to this invitation");
        }
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new IllegalArgumentException("Invitation is no longer pending");
        }
        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitation.setRespondedAt(LocalDateTime.now());
        invitationRepository.save(invitation);

        Long projectId = invitation.getProject().getId();
        if (!membershipRepository.existsByProjectIdAndUserEmail(projectId, current)) {
            ProjectMembership membership = new ProjectMembership();
            membership.setProject(invitation.getProject());
            membership.setUserEmail(current);
            membership.setRole(invitation.getRole());
            membership.setCreatedAt(LocalDateTime.now());
            membershipRepository.save(membership);
        }
        return toResponse(invitation);
    }

    public InvitationResponse decline(Long invitationId) {
        ProjectInvitation invitation = getOrThrow(invitationId);
        String current = requireUser();
        if (!current.equals(invitation.getInviteeEmail())) {
            throw new ForbiddenOperationException("Only the invitee may respond to this invitation");
        }
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new IllegalArgumentException("Invitation is no longer pending");
        }
        invitation.setStatus(InvitationStatus.DECLINED);
        invitation.setRespondedAt(LocalDateTime.now());
        invitationRepository.save(invitation);
        return toResponse(invitation);
    }

    private ProjectInvitation getOrThrow(Long id) {
        return invitationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found with id: " + id));
    }

    private String requireUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ForbiddenOperationException("Authentication is required");
        }
        String name = authentication.getName();
        if (name == null || name.trim().isEmpty() || "anonymousUser".equals(name)) {
            throw new ForbiddenOperationException("Authentication is required");
        }
        return name;
    }

    private InvitationResponse toResponse(ProjectInvitation invitation) {
        InvitationResponse response = new InvitationResponse();
        response.setId(invitation.getId());
        if (invitation.getProject() != null) {
            response.setProjectId(invitation.getProject().getId());
            response.setProjectName(invitation.getProject().getName());
        }
        response.setInviteeEmail(invitation.getInviteeEmail());
        response.setInviterEmail(invitation.getInviterEmail());
        response.setRole(invitation.getRole());
        response.setStatus(invitation.getStatus());
        response.setCreatedAt(invitation.getCreatedAt());
        response.setRespondedAt(invitation.getRespondedAt());
        return response;
    }
}
