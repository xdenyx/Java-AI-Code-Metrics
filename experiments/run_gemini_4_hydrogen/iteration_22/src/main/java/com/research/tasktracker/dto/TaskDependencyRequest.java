package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotNull;

public class TaskDependencyRequest {

    @NotNull(message = "Blocker task ID is required")
    private Long blockerTaskId;

    public TaskDependencyRequest() {
    }

    public TaskDependencyRequest(Long blockerTaskId) {
        this.blockerTaskId = blockerTaskId;
    }

    public Long getBlockerTaskId() {
        return blockerTaskId;
    }

    public void setBlockerTaskId(Long blockerTaskId) {
        this.blockerTaskId = blockerTaskId;
    }
}
