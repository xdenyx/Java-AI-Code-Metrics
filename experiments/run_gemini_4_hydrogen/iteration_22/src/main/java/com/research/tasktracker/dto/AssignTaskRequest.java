package com.research.tasktracker.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AssignTaskRequest {

    @NotBlank(message = "Assignee email is required")
    @Email(message = "Assignee email must be a valid email address")
    @Size(max = 255, message = "Assignee email must not exceed 255 characters")
    private String assigneeEmail;

    public AssignTaskRequest() {
    }

    public AssignTaskRequest(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }
}
