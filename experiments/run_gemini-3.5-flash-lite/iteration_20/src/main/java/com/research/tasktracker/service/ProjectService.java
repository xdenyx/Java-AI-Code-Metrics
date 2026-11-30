package com.research.tasktracker.service;

import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final AuditService auditService;

    public ProjectService(ProjectRepository projectRepository, ProjectMemberRepository projectMemberRepository, AuditService auditService) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.auditService = auditService;
    }

    public List<Project> getAllProjects() {
        String email = getCurrentUserEmail();
        boolean isAdmin = isCurrentUserAdmin();
        if (isAdmin) {
            return projectRepository.findAllActive();
        }
        List<ProjectMember> memberships = projectMemberRepository.findByUserEmail(email);
        List<Long> projectIds = memberships.stream()
                .filter(m -> m.getStatus() == InvitationStatus.ACCEPTED)
                .map(m -> m.getProject().getId())
                .collect(Collectors.toList());
        return projectRepository.findAllActiveById(projectIds);
    }

    public Optional<Project> getProjectById(Long id) {
        Optional<Project> projectOpt = projectRepository.findActiveById(id);
        if (projectOpt.isEmpty()) {
            return Optional.empty();
        }
        if (isCurrentUserAdmin() || isUserMemberOfProject(id, getCurrentUserEmail())) {
            return projectOpt;
        }
        throw new SecurityException("Unauthorized to access this project");
    }

    public Project createProject(Project project) {
        Project saved = projectRepository.save(project);
        String email = getCurrentUserEmail();
        if (email != null && !email.equals("anonymousUser")) {
            ProjectMember member = new ProjectMember(saved, email, ProjectRole.OWNER, InvitationStatus.ACCEPTED);
            projectMemberRepository.save(member);
        }
        auditService.log("CREATE", "Project", saved.getId(), "Created project: " + saved.getName());
        return saved;
    }

    public Project updateProject(Long id, Project projectDetails) {
        Project project = projectRepository.findActiveById(id)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + id));
        
        if (!isCurrentUserAdmin() && !isUserMaintainerOrOwner(id, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to update this project");
        }

        project.setName(projectDetails.getName());
        project.setDescription(projectDetails.getDescription());
        Project updated = projectRepository.save(project);
        auditService.log("UPDATE", "Project", updated.getId(), "Updated project: " + updated.getName());
        return updated;
    }

    public void deleteProject(Long id) {
        Project project = projectRepository.findActiveById(id)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + id));
        
        if (!isCurrentUserAdmin() && !isUserOwner(id, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to delete this project");
        }

        projectRepository.delete(project);
        auditService.log("DELETE", "Project", id, "Deleted project with id: " + id);
    }

    public ProjectMember inviteMember(Long projectId, String userEmail, ProjectRole role) {
        Project project = projectRepository.findActiveById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + projectId));

        if (!isCurrentUserAdmin() && !isUserMaintainerOrOwner(projectId, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to invite members to this project");
        }

        Optional<ProjectMember> existing = projectMemberRepository.findByProjectIdAndUserEmail(projectId, userEmail);
        if (existing.isPresent()) {
            ProjectMember member = existing.get();
            member.setRole(role);
            if (member.getStatus() == InvitationStatus.DECLINED) {
                member.setStatus(InvitationStatus.PENDING);
            }
            ProjectMember saved = projectMemberRepository.save(member);
            auditService.log("UPDATE", "ProjectMember", saved.getId(), "Re-invited/Updated member " + userEmail + " on project " + projectId);
            return saved;
        }

        ProjectMember newMember = new ProjectMember(project, userEmail, role, InvitationStatus.PENDING);
        ProjectMember saved = projectMemberRepository.save(newMember);
        auditService.log("CREATE", "ProjectMember", saved.getId(), "Invited member " + userEmail + " to project " + projectId);
        return saved;
    }

    public List<ProjectMember> getProjectMembers(Long projectId) {
        if (!projectRepository.existsActiveById(projectId)) {
            throw new RuntimeException("Project not found with id: " + projectId);
        }
        if (!isCurrentUserAdmin() && !isUserMemberOfProject(projectId, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to view project members");
        }
        return projectMemberRepository.findByProjectId(projectId);
    }

    public ProjectMember respondToInvitation(Long projectId, InvitationStatus status) {
        String email = getCurrentUserEmail();
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserEmail(projectId, email)
                .orElseThrow(() -> new RuntimeException("Invitation not found for user " + email + " on project " + projectId));

        if (member.getStatus() == InvitationStatus.ACCEPTED) {
            throw new IllegalStateException("Invitation is already accepted");
        }

        if (status != InvitationStatus.ACCEPTED && status != InvitationStatus.DECLINED) {
            throw new IllegalArgumentException("Invalid invitation response status");
        }

        member.setStatus(status);
        ProjectMember updated = projectMemberRepository.save(member);
        auditService.log("UPDATE", "ProjectMember", updated.getId(), "User " + email + " responded to invitation with " + status);
        return updated;
    }

    public boolean isUserMemberOfProject(Long projectId, String email) {
        return projectRepository.existsActiveById(projectId) && projectMemberRepository.existsByProjectIdAndUserEmailAndStatus(projectId, email, InvitationStatus.ACCEPTED);
    }

    public boolean isUserMaintainerOrOwner(Long projectId, String email) {
        Optional<ProjectMember> member = projectMemberRepository.findByProjectIdAndUserEmail(projectId, email);
        if (member.isPresent() && member.get().getStatus() == InvitationStatus.ACCEPTED) {
            ProjectRole r = member.get().getRole();
            return r == ProjectRole.OWNER || r == ProjectRole.MAINTAINER;
        }
        return false;
    }

    public boolean isUserOwner(Long projectId, String email) {
        Optional<ProjectMember> member = projectMemberRepository.findByProjectIdAndUserEmail(projectId, email);
        return member.isPresent() && member.get().getStatus() == InvitationStatus.ACCEPTED && member.get().getRole() == ProjectRole.OWNER;
    }

    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null && !auth.getName().equals("anonymousUser")) {
            return auth.getName();
        }
        return "system@research.com";
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities() != null) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
        }
        return false;
    }
}
