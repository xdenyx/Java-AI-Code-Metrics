package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;

import java.time.LocalDateTime;

public class SlaPolicyResponse {

    private Long id;
    private Long projectId;
    private TaskPriority priority;
    private int startWithinHours;
    private int resolveWithinHours;
    private LocalDateTime createdAt;

    public SlaPolicyResponse() {
    }

    public SlaPolicyResponse(Long id, Long projectId, TaskPriority priority,
                             int startWithinHours, int resolveWithinHours, LocalDateTime createdAt) {
        this.id = id;
        this.projectId = projectId;
        this.priority = priority;
        this.startWithinHours = startWithinHours;
        this.resolveWithinHours = resolveWithinHours;
        this.createdAt = createdAt;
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

    public int getStartWithinHours() {
        return startWithinHours;
    }

    public void setStartWithinHours(int startWithinHours) {
        this.startWithinHours = startWithinHours;
    }

    public int getResolveWithinHours() {
        return resolveWithinHours;
    }

    public void setResolveWithinHours(int resolveWithinHours) {
        this.resolveWithinHours = resolveWithinHours;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
