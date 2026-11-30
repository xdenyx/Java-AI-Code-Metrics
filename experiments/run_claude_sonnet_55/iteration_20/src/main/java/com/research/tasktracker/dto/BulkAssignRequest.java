package com.research.tasktracker.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public class BulkAssignRequest {

    @NotEmpty(message = "taskIds must not be empty")
    @Size(max = 100, message = "taskIds must contain at most 100 ids")
    private List<Long> taskIds;

    @NotBlank(message = "email must not be blank")
    @Email(message = "email must be valid")
    private String email;

    private BulkMode mode;

    public BulkAssignRequest() {
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public BulkMode getMode() {
        return mode;
    }

    public void setMode(BulkMode mode) {
        this.mode = mode;
    }
}
