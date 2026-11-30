package com.research.tasktracker.dto;

import com.research.tasktracker.model.BulkMode;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.ArrayList;
import java.util.List;

public class BulkReassignRequest {

    @NotEmpty(message = "taskIds must not be empty")
    private List<Long> taskIds = new ArrayList<>();

    @NotBlank(message = "Assignee email must not be blank")
    @Email(message = "Assignee email must be a valid email address")
    private String assigneeEmail;

    private BulkMode mode;

    public BulkReassignRequest() {
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds == null ? new ArrayList<>() : taskIds;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public BulkMode getMode() {
        return mode;
    }

    public void setMode(BulkMode mode) {
        this.mode = mode;
    }
}
