package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotEmpty;
import java.util.ArrayList;
import java.util.List;

public class BulkReassignRequest {

    @NotEmpty(message = "Task IDs list cannot be empty")
    @JsonAlias({"ids", "tasks"})
    private List<Long> taskIds = new ArrayList<Long>();

    @JsonAlias({"email", "assignee"})
    private String assigneeEmail;

    private BulkOperationMode mode = BulkOperationMode.BEST_EFFORT;

    public BulkReassignRequest() {
    }

    public BulkReassignRequest(List<Long> taskIds, String assigneeEmail) {
        this.taskIds = taskIds;
        this.assigneeEmail = assigneeEmail;
        this.mode = BulkOperationMode.BEST_EFFORT;
    }

    public BulkReassignRequest(List<Long> taskIds, String assigneeEmail, BulkOperationMode mode) {
        this.taskIds = taskIds;
        this.assigneeEmail = assigneeEmail;
        this.mode = mode;
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds != null ? taskIds : new ArrayList<Long>();
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public BulkOperationMode getMode() {
        return mode;
    }

    public void setMode(BulkOperationMode mode) {
        this.mode = mode;
    }
}
