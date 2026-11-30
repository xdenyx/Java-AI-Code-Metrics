package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class LabelRequest {

    @NotBlank(message = "Label name must not be blank")
    @Size(max = 100, message = "Label name must not exceed 100 characters")
    private String name;

    @NotBlank(message = "Label color must not be blank")
    @Pattern(regexp = "^#([A-Fa-f0-9]{6})$", message = "Color must be a hex value like #FFAA00")
    private String color;

    public LabelRequest() {
    }

    public LabelRequest(String name, String color) {
        this.name = name;
        this.color = color;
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
