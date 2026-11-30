package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public class LabelSnapshotDto {

    private Long originalId;

    @NotBlank(message = "Label name is required")
    @Size(max = 50, message = "Label name must not exceed 50 characters")
    private String name;

    @NotBlank(message = "Label color is required")
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Color must be a valid 6-digit hex color code (e.g., #FF5733)")
    private String color;

    private LocalDateTime createdAt;

    public LabelSnapshotDto() {
    }

    public LabelSnapshotDto(Long originalId, String name, String color, LocalDateTime createdAt) {
        this.originalId = originalId;
        this.name = name;
        this.color = color;
        this.createdAt = createdAt;
    }

    public Long getOriginalId() {
        return originalId;
    }

    public void setOriginalId(Long originalId) {
        this.originalId = originalId;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
