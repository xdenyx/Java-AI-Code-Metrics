package com.research.tasktracker.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class TaskChecklistItem {

    @Column(name = "title", nullable = false, length = 300)
    private String title;

    @Column(name = "completed", nullable = false)
    private boolean completed;

    public TaskChecklistItem() {
    }

    public TaskChecklistItem(String title, boolean completed) {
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