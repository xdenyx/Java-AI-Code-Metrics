package com.research.tasktracker.dto;

public class TaskBlockerRequest {

    private Long blockerTaskId;
    private Long dependencyTaskId;

    public TaskBlockerRequest() {
    }

    public TaskBlockerRequest(Long blockerTaskId) {
        this.blockerTaskId = blockerTaskId;
    }

    public Long getBlockerTaskId() {
        return blockerTaskId;
    }

    public void setBlockerTaskId(Long blockerTaskId) {
        this.blockerTaskId = blockerTaskId;
    }

    public Long getDependencyTaskId() {
        return dependencyTaskId;
    }

    public void setDependencyTaskId(Long dependencyTaskId) {
        this.dependencyTaskId = dependencyTaskId;
    }
}
