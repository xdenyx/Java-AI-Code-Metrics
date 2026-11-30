package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class TaskChecklistItemDto {

    @NotBlank(message = "Checklist item title is required")
    @Size(max = 300, message = "Checklist item title must not exceed 300 characters")
    private String title;

    private boolean completed;

    public TaskChecklistItemDto() {
    }

    public TaskChecklistItemDto(String title, boolean completed) {
        this.title = title;
        this.completed = completed;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }
}