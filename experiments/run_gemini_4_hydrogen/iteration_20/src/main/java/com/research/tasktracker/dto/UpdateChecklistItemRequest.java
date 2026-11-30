package com.research.tasktracker.dto;

public class UpdateChecklistItemRequest {

    private Boolean completed;

    public UpdateChecklistItemRequest() {
    }

    public UpdateChecklistItemRequest(Boolean completed) {
        this.completed = completed;
    }

    public Boolean getCompleted() {
        return completed;
    }

    public void setCompleted(Boolean completed) {
        this.completed = completed;
    }
}