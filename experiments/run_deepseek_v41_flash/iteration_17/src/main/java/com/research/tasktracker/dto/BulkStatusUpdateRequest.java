package com.research.tasktracker.dto;

import com.research.tasktracker.model.BulkMode;
import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

public class BulkStatusUpdateRequest {

    @NotEmpty(message = "taskIds must not be empty")
    private List<Long> taskIds = new ArrayList<>();

    @NotNull(message = "Target status is required")
    private TaskStatus status;

    @Size(max = 2000, message = "Resolution comment must not exceed 2000 characters")
    private String resolutionComment;

    private BulkMode mode;

    public BulkStatusUpdateRequest() {
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds == null ? new ArrayList<>() : taskIds;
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

    public BulkMode getMode() {
        return mode;
    }

    public void setMode(BulkMode mode) {
        this.mode = mode;
    }
}
