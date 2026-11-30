package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotNull;

public class TaskStatusTransitionRequest {

    @NotNull(message = "Target status is required")
    @JsonAlias({"toStatus", "targetStatus", "newStatus"})
    private TaskStatus status;

    @JsonAlias({"comment", "message", "reason"})
    private String resolutionComment;

    public TaskStatusTransitionRequest() {
    }

    public TaskStatusTransitionRequest(TaskStatus status) {
        this.status = status;
    }

    public TaskStatusTransitionRequest(TaskStatus status, String resolutionComment) {
        this.status = status;
        this.resolutionComment = resolutionComment;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public TaskStatus getToStatus() {
        return status;
    }

    public void setToStatus(TaskStatus toStatus) {
        this.status = toStatus;
    }

    public String getResolutionComment() {
        return resolutionComment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.resolutionComment = resolutionComment;
    }

    public String getComment() {
        return resolutionComment;
    }

    public void setComment(String comment) {
        this.resolutionComment = comment;
    }
}
