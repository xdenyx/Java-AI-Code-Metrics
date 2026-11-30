package com.research.tasktracker.dto;

public class AssignSprintRequest {

    private Long sprintId;

    public AssignSprintRequest() {
    }

    public AssignSprintRequest(Long sprintId) {
        this.sprintId = sprintId;
    }

    public Long getSprintId() {
        return sprintId;
    }

    public void setSprintId(Long sprintId) {
        this.sprintId = sprintId;
    }
}