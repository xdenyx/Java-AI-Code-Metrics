package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;

public class ChecklistItemRequest {

    @NotBlank(message = "Checklist item cannot be blank")
    @JsonAlias({"text", "title", "description"})
    private String item;

    public ChecklistItemRequest() {
    }

    public ChecklistItemRequest(String item) {
        this.item = item;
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
}
