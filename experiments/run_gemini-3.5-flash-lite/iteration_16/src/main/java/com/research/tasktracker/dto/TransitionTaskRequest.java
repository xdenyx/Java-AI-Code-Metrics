package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotNull;

public class TransitionTaskRequest {

    @NotNull(message = "Target status is required")
    private TaskStatus targetStatus;

    private String resolutionComment;

    public TransitionTaskRequest() {
    }

    public TransitionTaskRequest(TaskStatus targetStatus, String resolutionComment) {
        this.targetStatus = targetStatus;
        this.resolutionComment = resolutionComment;
    }

    public TaskStatus getTargetStatus() {
        return targetStatus;
    }

    public void setTargetStatus(TaskStatus targetStatus) {
        this.targetStatus = targetStatus;
    }

    public String getResolutionComment() {
        return resolutionComment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.resolutionComment = resolutionComment;
    }
}
