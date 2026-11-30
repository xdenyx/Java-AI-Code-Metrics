package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import java.time.LocalDateTime;

public class TaskLeadTimeResponse {

    private Long taskId;
    private String title;
    private TaskPriority priority;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private Double leadTimeHours;
    private Double cycleTimeHours;

    public TaskLeadTimeResponse() {
    }

    public TaskLeadTimeResponse(Long taskId, String title, TaskPriority priority, LocalDateTime createdAt, LocalDateTime startedAt, LocalDateTime completedAt, Double leadTimeHours, Double cycleTimeHours) {
        this.taskId = taskId;
        this.title = title;
        this.priority = priority;
        this.createdAt = createdAt;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.leadTimeHours = leadTimeHours;
        this.cycleTimeHours = cycleTimeHours;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public Double getLeadTimeHours() {
        return leadTimeHours;
    }

    public void setLeadTimeHours(Double leadTimeHours) {
        this.leadTimeHours = leadTimeHours;
    }

    public Double getCycleTimeHours() {
        return cycleTimeHours;
    }

    public void setCycleTimeHours(Double cycleTimeHours) {
        this.cycleTimeHours = cycleTimeHours;
    }
}
