package com.research.tasktracker.service;

import com.research.tasktracker.dto.MemberResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class MembershipService {

    private final ProjectMembershipRepository membershipRepository;

    public MembershipService(ProjectMembershipRepository membershipRepository) {
        this.membershipRepository = membershipRepository;
    }

    @Transactional(readOnly = true)
    public boolean hasAccess(Long projectId) {
        if (projectId == null) {
            return true;
        }
        long memberCount = membershipRepository.countByProjectId(projectId);
        if (memberCount == 0) {
            // Legacy projects without any explicit memberships remain accessible.
            return true;
        }
        String current = currentUser();
        if (current == null) {
            return false;
        }
        return membershipRepository.existsByProjectIdAndUserEmail(projectId, current);
    }

    public void requireAccess(Long projectId) {
        if (!hasAccess(projectId)) {
            throw new ForbiddenOperationException("You are not a member of project " + projectId);
        }
    }

    @Transactional(readOnly = true)
    public ProjectMembership findByProjectAndEmail(Long projectId, String email) {
        if (projectId == null || email == null) {
            return null;
        }
        return membershipRepository.findByProjectIdAndUserEmail(projectId, email).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> findByProject(Long projectId) {
        List<ProjectMembership> memberships = membershipRepository.findByProjectIdOrderByIdAsc(projectId);
        List<MemberResponse> responses = new ArrayList<>();
        for (ProjectMembership membership : memberships) {
            responses.add(toResponse(membership));
        }
        return responses;
    }

    public ProjectMembership addMember(Project project, String email, ProjectRole role) {
        ProjectMembership membership = new ProjectMembership();
        membership.setProject(project);
        membership.setUserEmail(email);
        membership.setRole(role == null ? ProjectRole.CONTRIBUTOR : role);
        membership.setCreatedAt(LocalDateTime.now());
        return membershipRepository.save(membership);
    }

    public void removeMember(Long memberId) {
        ProjectMembership membership = membershipRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Membership not found with id: " + memberId));
        String current = currentUser();
        if (current == null) {
            throw new ForbiddenOperationException("Authentication is required");
        }
        Long projectId = membership.getProject() == null ? null : membership.getProject().getId();
        ProjectMembership caller =
                membershipRepository.findByProjectIdAndUserEmail(projectId, current).orElse(null);
        if (caller == null || caller.getRole() != ProjectRole.OWNER) {
            throw new ForbiddenOperationException("Only a project OWNER may remove members");
        }
        if (membership.getRole() == ProjectRole.OWNER) {
            List<ProjectMembership> all = membershipRepository.findByProjectIdOrderByIdAsc(projectId);
            int remainingOwners = 0;
            for (ProjectMembership other : all) {
                if (other.getRole() == ProjectRole.OWNER && !other.getId().equals(membership.getId())) {
                    remainingOwners++;
                }
            }
            if (remainingOwners == 0) {
                throw new IllegalArgumentException("Cannot remove the last OWNER of the project");
            }
        }
        membershipRepository.delete(membership);
    }

    public String currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        String name = authentication.getName();
        if (name == null || name.trim().isEmpty() || "anonymousUser".equals(name)) {
            return null;
        }
        return name;
    }

    private MemberResponse toResponse(ProjectMembership membership) {
        MemberResponse response = new MemberResponse();
        response.setId(membership.getId());
        if (membership.getProject() != null) {
            response.setProjectId(membership.getProject().getId());
        }
        response.setUserEmail(membership.getUserEmail());
        response.setRole(membership.getRole());
        response.setCreatedAt(membership.getCreatedAt());
        return response;
    }
}
