package com.research.tasktracker.dto;

import com.research.tasktracker.model.BulkExecutionMode;
import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

public class BulkTaskStatusUpdateRequest {

    @NotEmpty(message = "Task IDs list is required")
    private List<Long> taskIds = new ArrayList<>();

    @NotNull(message = "Target status is required")
    private TaskStatus status;

    @Size(max = 1000, message = "Resolution comment must not exceed 1000 characters")
    private String resolutionComment;

    private BulkExecutionMode mode;

    public BulkTaskStatusUpdateRequest() {
    }

    public BulkTaskStatusUpdateRequest(List<Long> taskIds, TaskStatus status, String resolutionComment, BulkExecutionMode mode) {
        this.taskIds = taskIds != null ? new ArrayList<>(taskIds) : new ArrayList<>();
        this.status = status;
        this.resolutionComment = resolutionComment;
        this.mode = mode;
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds != null ? new ArrayList<>(taskIds) : new ArrayList<>();
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public String getResolutionComment() {
        return resolutionComment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.resolutionComment = resolutionComment;
    }

    public BulkExecutionMode getMode() {
        return mode;
    }

    public void setMode(BulkExecutionMode mode) {
        this.mode = mode;
    }
}
