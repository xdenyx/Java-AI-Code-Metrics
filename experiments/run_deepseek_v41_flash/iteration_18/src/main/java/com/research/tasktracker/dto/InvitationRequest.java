package com.research.tasktracker.dto;

import com.research.tasktracker.model.ProjectRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class InvitationRequest {

    @NotBlank(message = "Invitee email must not be blank")
    @Email(message = "Invitee email must be a valid email address")
    private String inviteeEmail;

    private ProjectRole role;

    public InvitationRequest() {
    }

    public InvitationRequest(String inviteeEmail, ProjectRole role) {
        this.inviteeEmail = inviteeEmail;
        this.role = role;
    }

    public String getInviteeEmail() {
        return inviteeEmail;
    }

    public void setInviteeEmail(String inviteeEmail) {
        this.inviteeEmail = inviteeEmail;
    }

    public ProjectRole getRole() {
        return role;
    }

    public void setRole(ProjectRole role) {
        this.role = role;
    }
}
