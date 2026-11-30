package com.research.tasktracker.service;

import com.research.tasktracker.dto.InvitationRequest;
import com.research.tasktracker.dto.InvitationResponse;
import com.research.tasktracker.dto.MemberResponse;
import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.ProjectInvitation;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.repository.ProjectInvitationRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Project membership rules. A project without any members is treated as an open
 * (legacy) project; once it has members, only members and global admins may access it.
 */
@Service
public class MembershipService {

    private final ProjectMemberRepository members;
    private final ProjectInvitationRepository invitations;
    private final ProjectRepository projects;
    private final UserRepository users;
    private final AuditService auditService;

    public MembershipService(ProjectMemberRepository members, ProjectInvitationRepository invitations,
                             ProjectRepository projects, UserRepository users,
                             AuditService auditService) {
        this.members = members;
        this.invitations = invitations;
        this.projects = projects;
        this.users = users;
        this.auditService = auditService;
    }

    public boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        for (GrantedAuthority a : auth.getAuthorities()) {
            if ("ROLE_ADMIN".equals(a.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    @Transactional(readOnly = true)
    public boolean canAccess(Long projectId, String username, boolean admin) {
        if (admin) {
            return true;
        }
        if (!members.existsByProjectId(projectId)) {
            return true;
        }
        return username != null && members.findByProjectIdAndUsername(projectId, username).isPresent();
    }

    @Transactional(readOnly = true)
    public void requireAccess(Long projectId) {
        if (!canAccess(projectId, auditService.currentPrincipal(), isAdmin())) {
            throw new ForbiddenOperationException("You are not a member of this project");
        }
    }

    /**
     * Allows global admins and project owners only.
     */
    @Transactional(readOnly = true)
    public void requireOwnerOrAdmin(Long projectId) {
        if (isAdmin()) {
            return;
        }
        String me = auditService.currentPrincipal();
        boolean owner = members.findByProjectIdAndUsername(projectId, me)
                .map(m -> m.getRole() == ProjectRole.OWNER)
                .orElse(false);
        if (!owner) {
            throw new ForbiddenOperationException("Only project owners or admins can do this");
        }
    }

    @Transactional
    public void addOwner(Long projectId, String username) {
        if (username == null || username.isEmpty() || "anonymous".equals(username)) {
            return;
        }
        if (!members.findByProjectIdAndUsername(projectId, username).isPresent()) {
            members.save(new ProjectMember(projectId, username, ProjectRole.OWNER));
        }
    }

    @Transactional
    public void removeAllForProject(Long projectId) {
        members.deleteByProjectId(projectId);
        invitations.deleteByProjectId(projectId);
    }

    @Transactional
    public InvitationResponse invite(Long projectId, InvitationRequest request) {
        requireProject(projectId);
        String actor = auditService.currentPrincipal();
        ProjectRole effective = effectiveRole(projectId, actor);
        ProjectRole requested = request.getRole();
        if (requested == null) {
            throw new InvalidRequestException("role is required");
        }
        if (effective == ProjectRole.CONTRIBUTOR) {
            throw new ForbiddenOperationException("Contributors cannot invite users");
        }
        if (effective == ProjectRole.MAINTAINER && requested != ProjectRole.CONTRIBUTOR) {
            throw new ForbiddenOperationException("Maintainers can only invite contributors");
        }
        String invitee = request.getUsername() == null ? "" : request.getUsername().trim();
        if (invitee.isEmpty()) {
            throw new InvalidRequestException("username is required");
        }
        if (!users.existsByUsername(invitee)) {
            throw new ResourceNotFoundException("User not found: " + invitee);
        }
        if (members.findByProjectIdAndUsername(projectId, invitee).isPresent()) {
            throw new DuplicateResourceException(invitee + " is already a member of this project");
        }
        if (invitations.existsByProjectIdAndInviteeAndStatus(projectId, invitee, InvitationStatus.PENDING)) {
            throw new DuplicateResourceException("A pending invitation already exists for " + invitee);
        }
        ProjectInvitation inv = new ProjectInvitation();
        inv.setProjectId(projectId);
        inv.setInvitee(invitee);
        inv.setInvitedBy(actor);
        inv.setRole(requested);
        inv.setStatus(InvitationStatus.PENDING);
        inv.setCreatedAt(LocalDateTime.now());
        ProjectInvitation saved = invitations.save(inv);
        auditService.record("Invitation", saved.getId(), "INVITE",
                "projectId=" + projectId + ", invitee=" + invitee + ", role=" + requested);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> listProjectInvitations(Long projectId) {
        requireProject(projectId);
        ProjectRole effective = effectiveRole(projectId, auditService.currentPrincipal());
        if (effective == ProjectRole.CONTRIBUTOR) {
            throw new ForbiddenOperationException("Contributors cannot view invitations");
        }
        List<InvitationResponse> result = new ArrayList<>();
        for (ProjectInvitation i : invitations.findByProjectIdOrderByIdAsc(projectId)) {
            result.add(toResponse(i));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> myInvitations(InvitationStatus status) {
        String me = auditService.currentPrincipal();
        List<ProjectInvitation> found = status == null
                ? invitations.findByInviteeOrderByIdDesc(me)
                : invitations.findByInviteeAndStatusOrderByIdDesc(me, status);
        List<InvitationResponse> result = new ArrayList<>();
        for (ProjectInvitation i : found) {
            result.add(toResponse(i));
        }
        return result;
    }

    @Transactional
    public InvitationResponse accept(Long invitationId) {
        return respond(invitationId, true);
    }

    @Transactional
    public InvitationResponse decline(Long invitationId) {
        return respond(invitationId, false);
    }

    private InvitationResponse respond(Long invitationId, boolean accept) {
        ProjectInvitation inv = invitations.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found with id " + invitationId));
        String me = auditService.currentPrincipal();
        if (!inv.getInvitee().equals(me)) {
            throw new ForbiddenOperationException("Only the invitee can respond to this invitation");
        }
        if (inv.getStatus() != InvitationStatus.PENDING) {
            throw new DuplicateResourceException("Invitation was already " + inv.getStatus());
        }
        inv.setStatus(accept ? InvitationStatus.ACCEPTED : InvitationStatus.DECLINED);
        inv.setRespondedAt(LocalDateTime.now());
        if (accept && !members.findByProjectIdAndUsername(inv.getProjectId(), me).isPresent()) {
            members.save(new ProjectMember(inv.getProjectId(), me, inv.getRole()));
        }
        ProjectInvitation saved = invitations.save(inv);
        auditService.record("Invitation", saved.getId(), accept ? "ACCEPT" : "DECLINE",
                "projectId=" + saved.getProjectId());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> listMembers(Long projectId) {
        requireProject(projectId);
        List<MemberResponse> result = new ArrayList<>();
        for (ProjectMember m : members.findByProjectIdOrderByIdAsc(projectId)) {
            result.add(new MemberResponse(projectId, m.getUsername(), m.getRole()));
        }
        return result;
    }

    @Transactional
    public MemberResponse changeRole(Long projectId, String username, ProjectRole role) {
        requireProject(projectId);
        ProjectRole effective = effectiveRole(projectId, auditService.currentPrincipal());
        if (effective != ProjectRole.OWNER) {
            throw new ForbiddenOperationException("Only owners can change member roles");
        }
        if (role == null) {
            throw new InvalidRequestException("role is required");
        }
        ProjectMember m = members.findByProjectIdAndUsername(projectId, username)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found: " + username));
        if (m.getRole() == ProjectRole.OWNER && role != ProjectRole.OWNER
                && members.countByProjectIdAndRole(projectId, ProjectRole.OWNER) <= 1) {
            throw new InvalidRequestException("A project must keep at least one owner");
        }
        ProjectRole previous = m.getRole();
        m.setRole(role);
        members.save(m);
        auditService.record("ProjectMember", projectId, "ROLE_CHANGE",
                "username=" + username + ", " + previous + "->" + role);
        return new MemberResponse(projectId, username, role);
    }

    @Transactional
    public void removeMember(Long projectId, String username) {
        requireProject(projectId);
        String actor = auditService.currentPrincipal();
        boolean self = actor.equals(username);
        if (!self && effectiveRole(projectId, actor) != ProjectRole.OWNER) {
            throw new ForbiddenOperationException("Only owners can remove other members");
        }
        ProjectMember m = members.findByProjectIdAndUsername(projectId, username)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found: " + username));
        if (m.getRole() == ProjectRole.OWNER
                && members.countByProjectIdAndRole(projectId, ProjectRole.OWNER) <= 1) {
            throw new InvalidRequestException("A project must keep at least one owner");
        }
        members.delete(m);
        auditService.record("ProjectMember", projectId, "REMOVE", "username=" + username);
    }

    private ProjectRole effectiveRole(Long projectId, String actor) {
        if (isAdmin()) {
            return ProjectRole.OWNER;
        }
        return members.findByProjectIdAndUsername(projectId, actor)
                .map(ProjectMember::getRole)
                .orElseThrow(() -> new ForbiddenOperationException("You are not a member of this project"));
    }

    private void requireProject(Long projectId) {
        if (!projects.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id " + projectId);
        }
    }

    private InvitationResponse toResponse(ProjectInvitation i) {
        InvitationResponse r = new InvitationResponse();
        r.setId(i.getId());
        r.setProjectId(i.getProjectId());
        r.setInvitee(i.getInvitee());
        r.setInvitedBy(i.getInvitedBy());
        r.setRole(i.getRole());
        r.setStatus(i.getStatus());
        r.setCreatedAt(i.getCreatedAt());
        r.setRespondedAt(i.getRespondedAt());
        return r;
    }
}
