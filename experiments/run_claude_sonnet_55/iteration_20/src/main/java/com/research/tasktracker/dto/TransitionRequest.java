package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class TransitionRequest {

    @NotNull(message = "status must not be null")
    private TaskStatus status;

    @Size(max = 1000, message = "comment must be at most 1000 characters")
    private String comment;

    public TransitionRequest() {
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
}
