package com.research.tasktracker.dto;

public class ChecklistItemResponse {

    private Long id;
    private String item;
    private boolean completed;

    public ChecklistItemResponse() {
    }

    public ChecklistItemResponse(Long id, String item, boolean completed) {
        this.id = id;
        this.item = item;
        this.completed = completed;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getItem() {
        return item;
    }

    public void setItem(String item) {
        this.item = item;
    }

    public String getText() {
        return item;
    }

    public void setText(String text) {
        this.item = text;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }
}
