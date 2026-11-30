package com.research.tasktracker.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class WorkLogResponse {

    private Long id;
    private Long taskId;
    private Double hoursSpent;
    private LocalDate workDate;
    private String description;
    private String userUsername;
    private String userEmail;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public WorkLogResponse() {
    }

    public WorkLogResponse(Long id, Long taskId, Double hoursSpent, LocalDate workDate, String description, String userUsername, String userEmail, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.taskId = taskId;
        this.hoursSpent = hoursSpent;
        this.workDate = workDate;
        this.description = description;
        this.userUsername = userUsername;
        this.userEmail = userEmail;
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

    public Double getHoursSpent() {
        return hoursSpent;
    }

    public void setHoursSpent(Double hoursSpent) {
        this.hoursSpent = hoursSpent;
    }

    public Double getHours() {
        return hoursSpent;
    }

    public void setHours(Double hours) {
        this.hoursSpent = hours;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public LocalDate getDate() {
        return workDate;
    }

    public void setDate(LocalDate date) {
        this.workDate = date;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getUserUsername() {
        return userUsername;
    }

    public void setUserUsername(String userUsername) {
        this.userUsername = userUsername;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public String getUser() {
        return userUsername != null ? userUsername : userEmail;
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
