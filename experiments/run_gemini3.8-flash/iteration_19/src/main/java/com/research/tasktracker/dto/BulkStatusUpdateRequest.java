package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;

public class BulkStatusUpdateRequest {

    @NotEmpty(message = "Task IDs list cannot be empty")
    @JsonAlias({"ids", "tasks"})
    private List<Long> taskIds = new ArrayList<Long>();

    @NotNull(message = "Target status is required")
    @JsonAlias({"toStatus", "targetStatus", "newStatus"})
    private TaskStatus status;

    @JsonAlias({"resolutionComment", "reason"})
    private String comment;

    private BulkOperationMode mode = BulkOperationMode.BEST_EFFORT;

    public BulkStatusUpdateRequest() {
    }

    public BulkStatusUpdateRequest(List<Long> taskIds, TaskStatus status) {
        this.taskIds = taskIds;
        this.status = status;
        this.mode = BulkOperationMode.BEST_EFFORT;
    }

    public BulkStatusUpdateRequest(List<Long> taskIds, TaskStatus status, String comment) {
        this.taskIds = taskIds;
        this.status = status;
        this.comment = comment;
        this.mode = BulkOperationMode.BEST_EFFORT;
    }

    public BulkStatusUpdateRequest(List<Long> taskIds, TaskStatus status, String comment, BulkOperationMode mode) {
        this.taskIds = taskIds;
        this.status = status;
        this.comment = comment;
        this.mode = mode;
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds != null ? taskIds : new ArrayList<Long>();
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public String getResolutionComment() {
        return comment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.comment = resolutionComment;
    }

    public BulkOperationMode getMode() {
        return mode;
    }

    public void setMode(BulkOperationMode mode) {
        this.mode = mode;
    }
}
