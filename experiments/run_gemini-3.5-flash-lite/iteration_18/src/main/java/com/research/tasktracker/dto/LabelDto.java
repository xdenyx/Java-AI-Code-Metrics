package com.research.tasktracker.dto;

import com.research.tasktracker.model.Label;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDateTime;

public class LabelDto {

    private Long id;
    private Long projectId;

    @NotBlank(message = "Label name is required")
    private String name;

    @NotBlank(message = "Hex color is required")
    @Pattern(regexp = "^#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{3})$", message = "Invalid hex color format")
    private String hexColor;

    private LocalDateTime createdAt;

    public LabelDto() {
    }

    public LabelDto(Long id, Long projectId, String name, String hexColor, LocalDateTime createdAt) {
        this.id = id;
        this.projectId = projectId;
        this.name = name;
        this.hexColor = hexColor;
        this.createdAt = createdAt;
    }

    public static LabelDto fromEntity(Label label) {
        Long pId = label.getProject() != null ? label.getProject().getId() : null;
        return new LabelDto(
                label.getId(),
                pId,
                label.getName(),
                label.getHexColor(),
                label.getCreatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getHexColor() {
        return hexColor;
    }

    public void setHexColor(String hexColor) {
        this.hexColor = hexColor;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
