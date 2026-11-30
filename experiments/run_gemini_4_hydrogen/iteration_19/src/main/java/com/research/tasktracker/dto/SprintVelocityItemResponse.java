package com.research.tasktracker.dto;

import com.research.tasktracker.model.SprintStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class SprintVelocityItemResponse {

    private Long sprintId;
    private String sprintName;
    private SprintStatus status;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDateTime completedAt;
    private int totalTasks;
    private int completedTasks;
    private double totalEstimatedHours;
    private double completedEstimatedHours;
    private double totalLoggedHours;

    public SprintVelocityItemResponse() {
    }

    public SprintVelocityItemResponse(
            Long sprintId,
            String sprintName,
            SprintStatus status,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime completedAt,
            int totalTasks,
            int completedTasks,
            double totalEstimatedHours,
            double completedEstimatedHours,
            double totalLoggedHours) {
        this.sprintId = sprintId;
        this.sprintName = sprintName;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
        this.completedAt = completedAt;
        this.totalTasks = totalTasks;
        this.completedTasks = completedTasks;
        this.totalEstimatedHours = totalEstimatedHours;
        this.completedEstimatedHours = completedEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
    }

    public Long getSprintId() {
        return sprintId;
    }

    public void setSprintId(Long sprintId) {
        this.sprintId = sprintId;
    }

    public String getSprintName() {
        return sprintName;
    }

    public void setSprintName(String sprintName) {
        this.sprintName = sprintName;
    }

    public SprintStatus getStatus() {
        return status;
    }

    public void setStatus(SprintStatus status) {
        this.status = status;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getCompletedTasks() {
        return completedTasks;
    }

    public void setCompletedTasks(int completedTasks) {
        this.completedTasks = completedTasks;
    }

    public double getTotalEstimatedHours() {
        return totalEstimatedHours;
    }

    public void setTotalEstimatedHours(double totalEstimatedHours) {
        this.totalEstimatedHours = totalEstimatedHours;
    }

    public double getCompletedEstimatedHours() {
        return completedEstimatedHours;
    }

    public void setCompletedEstimatedHours(double completedEstimatedHours) {
        this.completedEstimatedHours = completedEstimatedHours;
    }

    public double getTotalLoggedHours() {
        return totalLoggedHours;
    }

    public void setTotalLoggedHours(double totalLoggedHours) {
        this.totalLoggedHours = totalLoggedHours;
    }
}