package com.research.tasktracker.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public class BulkAssignRequest {

    @NotEmpty(message = "Task IDs are required")
    private List<Long> taskIds;

    @NotBlank(message = "Assignee email is required")
    @Email(message = "Invalid email format")
    private String assigneeEmail;

    private boolean bestEffort;

    public BulkAssignRequest() {
    }

    public BulkAssignRequest(List<Long> taskIds, String assigneeEmail, boolean bestEffort) {
        this.taskIds = taskIds;
        this.assigneeEmail = assigneeEmail;
        this.bestEffort = bestEffort;
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public boolean isBestEffort() {
        return bestEffort;
    }

    public void setBestEffort(boolean bestEffort) {
        this.bestEffort = bestEffort;
    }
}
