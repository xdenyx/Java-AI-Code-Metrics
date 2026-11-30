package com.research.tasktracker.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class AssignTaskRequest {

    @NotBlank(message = "Assignee email is required")
    @Email(message = "Assignee must be a valid email")
    private String email;

    public AssignTaskRequest() {
    }

    public AssignTaskRequest(String email) {
        this.email = email;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
