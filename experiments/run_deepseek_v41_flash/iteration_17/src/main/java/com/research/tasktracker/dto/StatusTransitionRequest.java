package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class StatusTransitionRequest {

    @NotNull(message = "Target status is required")
    private TaskStatus status;

    @Size(max = 2000, message = "Resolution comment must not exceed 2000 characters")
    private String resolutionComment;

    public StatusTransitionRequest() {
    }

    public StatusTransitionRequest(TaskStatus status, String resolutionComment) {
        this.status = status;
        this.resolutionComment = resolutionComment;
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
}
