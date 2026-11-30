package com.research.tasktracker.dto;

public class ExportChecklistItemDto {

    private String item;
    private boolean completed;

    public ExportChecklistItemDto() {
    }

    public ExportChecklistItemDto(String item, boolean completed) {
        this.item = item;
        this.completed = completed;
    }

    public String getItem() {
        return item;
    }

    public void setItem(String item) {
        this.item = item;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }
}
