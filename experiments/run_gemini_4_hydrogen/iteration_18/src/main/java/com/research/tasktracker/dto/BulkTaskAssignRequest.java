package com.research.tasktracker.dto;

import com.research.tasktracker.model.BulkExecutionMode;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

public class BulkTaskAssignRequest {

    @NotEmpty(message = "Task IDs list is required")
    private List<Long> taskIds = new ArrayList<>();

    @NotBlank(message = "Assignee email is required")
    @Email(message = "Assignee email must be a valid email address")
    @Size(max = 255, message = "Assignee email must not exceed 255 characters")
    private String assigneeEmail;

    private BulkExecutionMode mode;

    public BulkTaskAssignRequest() {
    }

    public BulkTaskAssignRequest(List<Long> taskIds, String assigneeEmail, BulkExecutionMode mode) {
        this.taskIds = taskIds != null ? new ArrayList<>(taskIds) : new ArrayList<>();
        this.assigneeEmail = assigneeEmail;
        this.mode = mode;
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds != null ? new ArrayList<>(taskIds) : new ArrayList<>();
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public BulkExecutionMode getMode() {
        return mode;
    }

    public void setMode(BulkExecutionMode mode) {
        this.mode = mode;
    }
}
