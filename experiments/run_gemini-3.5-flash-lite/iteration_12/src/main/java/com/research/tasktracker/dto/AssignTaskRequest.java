package com.research.tasktracker.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class AssignTaskRequest {

    @NotBlank(message = "Assignee email is required")
    @Email(message = "Invalid email format")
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
