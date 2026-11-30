package com.research.tasktracker.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class AssignRequest {

    @NotBlank(message = "email must not be blank")
    @Email(message = "email must be valid")
    private String email;

    public AssignRequest() {
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
