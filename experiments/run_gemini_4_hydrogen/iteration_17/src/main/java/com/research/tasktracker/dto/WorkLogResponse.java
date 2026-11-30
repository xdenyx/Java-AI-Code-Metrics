package com.research.tasktracker.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class WorkLogResponse {

    private Long id;
    private Long taskId;
    private Long projectId;
    private String authorEmail;
    private String authorName;
    private Double spentHours;
    private LocalDate workDate;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public WorkLogResponse() {
    }

    public WorkLogResponse(
            Long id,
            Long taskId,
            Long projectId,
            String authorEmail,
            String authorName,
            Double spentHours,
            LocalDate workDate,
            String description,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this.id = id;
        this.taskId = taskId;
        this.projectId = projectId;
        this.authorEmail = authorEmail;
        this.authorName = authorName;
        this.spentHours = spentHours;
        this.workDate = workDate;
        this.description = description;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getAuthorEmail() {
        return authorEmail;
    }

    public void setAuthorEmail(String authorEmail) {
        this.authorEmail = authorEmail;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String authorName) {
        this.authorName = authorName;
    }

    public Double getSpentHours() {
        return spentHours;
    }

    public void setSpentHours(Double spentHours) {
        this.spentHours = spentHours;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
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
