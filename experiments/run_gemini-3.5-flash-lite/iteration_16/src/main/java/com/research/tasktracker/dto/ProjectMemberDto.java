package com.research.tasktracker.dto;

import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import java.time.LocalDateTime;

public class ProjectMemberDto {

    private Long id;
    private Long projectId;
    private String userEmail;
    private ProjectRole role;
    private InvitationStatus status;
    private LocalDateTime createdAt;

    public ProjectMemberDto() {
    }

    public ProjectMemberDto(Long id, Long projectId, String userEmail, ProjectRole role, InvitationStatus status, LocalDateTime createdAt) {
        this.id = id;
        this.projectId = projectId;
        this.userEmail = userEmail;
        this.role = role;
        this.status = status;
        this.createdAt = createdAt;
    }

    public static ProjectMemberDto fromEntity(ProjectMember member) {
        Long pId = member.getProject() != null ? member.getProject().getId() : null;
        return new ProjectMemberDto(
                member.getId(),
                pId,
                member.getUserEmail(),
                member.getRole(),
                member.getStatus(),
                member.getCreatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public ProjectRole getRole() {
        return role;
    }

    public void setRole(ProjectRole role) {
        this.role = role;
    }

    public InvitationStatus getStatus() {
        return status;
    }

    public void setStatus(InvitationStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
