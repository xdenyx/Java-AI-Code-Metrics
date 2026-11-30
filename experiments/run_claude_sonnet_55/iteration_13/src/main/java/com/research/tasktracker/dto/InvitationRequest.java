package com.research.tasktracker.dto;

import com.research.tasktracker.model.ProjectRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class InvitationRequest {

    @NotBlank(message = "username must not be blank")
    private String username;

    @NotNull(message = "role must not be null")
    private ProjectRole role;

    public InvitationRequest() {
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
