package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public class BulkStatusRequest {

    @NotEmpty(message = "taskIds must not be empty")
    @Size(max = 100, message = "taskIds must contain at most 100 ids")
    private List<Long> taskIds;

    @NotNull(message = "status must not be null")
    private TaskStatus status;

    @Size(max = 1000, message = "comment must be at most 1000 characters")
    private String comment;

    private BulkMode mode;

    public BulkStatusRequest() {
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds;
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

    public BulkMode getMode() {
        return mode;
    }

    public void setMode(BulkMode mode) {
        this.mode = mode;
    }
}
