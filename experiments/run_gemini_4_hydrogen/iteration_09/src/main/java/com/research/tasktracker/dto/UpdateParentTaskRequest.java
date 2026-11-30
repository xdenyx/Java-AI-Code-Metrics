package com.research.tasktracker.dto;

public class UpdateParentTaskRequest {

    private Long parentTaskId;

    public UpdateParentTaskRequest() {
    }

    public UpdateParentTaskRequest(Long parentTaskId) {
        this.parentTaskId = parentTaskId;
    }

    public Long getParentTaskId() {
        return parentTaskId;
    }

    public void setParentTaskId(Long parentTaskId) {
        this.parentTaskId = parentTaskId;
    }
}
