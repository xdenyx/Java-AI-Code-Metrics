package com.research.tasktracker.dto;

import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.TaskPriority;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public class SlaPolicyDto {

    private Long id;
    private Long projectId;

    @NotNull(message = "Priority is required")
    private TaskPriority priority;

    @Min(value = 1, message = "Response hours must be at least 1")
    private int responseHours;

    @Min(value = 1, message = "Resolution hours must be at least 1")
    private int resolutionHours;

    private LocalDateTime createdAt;

    public SlaPolicyDto() {
    }

    public SlaPolicyDto(Long id, Long projectId, TaskPriority priority, int responseHours, int resolutionHours, LocalDateTime createdAt) {
        this.id = id;
        this.projectId = projectId;
        this.priority = priority;
        this.responseHours = responseHours;
        this.resolutionHours = resolutionHours;
        this.createdAt = createdAt;
    }

    public static SlaPolicyDto fromEntity(SlaPolicy policy) {
        Long pId = policy.getProject() != null ? policy.getProject().getId() : null;
        return new SlaPolicyDto(
                policy.getId(),
                pId,
                policy.getPriority(),
                policy.getResponseHours(),
                policy.getResolutionHours(),
                policy.getCreatedAt()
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

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public int getResponseHours() {
        return responseHours;
    }

    public void setResponseHours(int responseHours) {
        this.responseHours = responseHours;
    }

    public int getResolutionHours() {
        return resolutionHours;
    }

    public void setResolutionHours(int resolutionHours) {
        this.resolutionHours = resolutionHours;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
