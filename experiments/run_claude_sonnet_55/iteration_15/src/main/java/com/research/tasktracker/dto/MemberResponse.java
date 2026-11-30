package com.research.tasktracker.dto;

import com.research.tasktracker.model.ProjectRole;

public class MemberResponse {

    private Long projectId;
    private String username;
    private ProjectRole role;

    public MemberResponse() {
    }

    public MemberResponse(Long projectId, String username, ProjectRole role) {
        this.projectId = projectId;
        this.username = username;
        this.role = role;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public ProjectRole getRole() {
        return role;
    }

    public void setRole(ProjectRole role) {
        this.role = role;
    }
}
