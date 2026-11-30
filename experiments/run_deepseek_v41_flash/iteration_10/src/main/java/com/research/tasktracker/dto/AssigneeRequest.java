package com.research.tasktracker.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class AssigneeRequest {

    @NotBlank(message = "Assignee email must not be blank")
    @Email(message = "Assignee email must be a valid email address")
    private String email;

    public AssigneeRequest() {
    }

    public AssigneeRequest(String email) {
        this.email = email;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
