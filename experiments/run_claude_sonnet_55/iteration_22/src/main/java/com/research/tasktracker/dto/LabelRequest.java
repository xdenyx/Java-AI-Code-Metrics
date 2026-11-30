package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class LabelRequest {

    @NotBlank(message = "name must not be blank")
    @Size(max = 50, message = "name must be at most 50 characters")
    private String name;

    @NotBlank(message = "color must not be blank")
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "color must be a hex color like #RRGGBB")
    private String color;

    public LabelRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }
}
