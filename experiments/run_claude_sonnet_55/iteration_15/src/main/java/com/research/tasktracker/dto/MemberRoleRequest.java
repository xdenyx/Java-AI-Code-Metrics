package com.research.tasktracker.dto;

import com.research.tasktracker.model.ProjectRole;
import jakarta.validation.constraints.NotNull;

public class MemberRoleRequest {

    @NotNull(message = "role must not be null")
    private ProjectRole role;

    public MemberRoleRequest() {
    }

    public ProjectRole getRole() {
        return role;
    }

    public void setRole(ProjectRole role) {
        this.role = role;
    }
}
