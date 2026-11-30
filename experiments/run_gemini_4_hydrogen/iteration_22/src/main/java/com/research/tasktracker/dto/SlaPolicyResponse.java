package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import java.time.LocalDateTime;

public class SlaPolicyResponse {

    private Long id;
    private Long projectId;
    private TaskPriority priority;
    private Integer startWithinHours;
    private Integer resolveWithinHours;
    private boolean autoEscalatePriority;
    private boolean reassignToOwner;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public SlaPolicyResponse() {
    }

    public SlaPolicyResponse(
            Long id,
            Long projectId,
            TaskPriority priority,
            Integer startWithinHours,
            Integer resolveWithinHours,
            boolean autoEscalatePriority,
            boolean reassignToOwner,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this.id = id;
        this.projectId = projectId;
        this.priority = priority;
        this.startWithinHours = startWithinHours;
        this.resolveWithinHours = resolveWithinHours;
        this.autoEscalatePriority = autoEscalatePriority;
        this.reassignToOwner = reassignToOwner;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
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

    public Integer getStartWithinHours() {
        return startWithinHours;
    }

    public void setStartWithinHours(Integer startWithinHours) {
        this.startWithinHours = startWithinHours;
    }

    public Integer getResolveWithinHours() {
        return resolveWithinHours;
    }

    public void setResolveWithinHours(Integer resolveWithinHours) {
        this.resolveWithinHours = resolveWithinHours;
    }

    public boolean isAutoEscalatePriority() {
        return autoEscalatePriority;
    }

    public void setAutoEscalatePriority(boolean autoEscalatePriority) {
        this.autoEscalatePriority = autoEscalatePriority;
    }

    public boolean isReassignToOwner() {
        return reassignToOwner;
    }

    public void setReassignToOwner(boolean reassignToOwner) {
        this.reassignToOwner = reassignToOwner;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
