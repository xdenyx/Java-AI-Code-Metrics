package com.research.tasktracker.dto;

import com.research.tasktracker.model.SprintStatus;

public class SprintVelocityResponse {

    private Long sprintId;
    private String sprintName;
    private SprintStatus status;
    private int completedTasks;
    private Double completedEstimatedHours;
    private int totalTasks;
    private Double totalEstimatedHours;
    private Double totalLoggedHours;

    public SprintVelocityResponse() {
    }

    public SprintVelocityResponse(Long sprintId, String sprintName, SprintStatus status, int completedTasks, Double completedEstimatedHours, int totalTasks, Double totalEstimatedHours, Double totalLoggedHours) {
        this.sprintId = sprintId;
        this.sprintName = sprintName;
        this.status = status;
        this.completedTasks = completedTasks;
        this.completedEstimatedHours = completedEstimatedHours;
        this.totalTasks = totalTasks;
        this.totalEstimatedHours = totalEstimatedHours;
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

    public int getCompletedTasks() {
        return completedTasks;
    }

    public void setCompletedTasks(int completedTasks) {
        this.completedTasks = completedTasks;
    }

    public int getCompletedTaskCount() {
        return completedTasks;
    }

    public void setCompletedTaskCount(int completedTaskCount) {
        this.completedTasks = completedTaskCount;
    }

    public Double getCompletedEstimatedHours() {
        return completedEstimatedHours;
    }

    public void setCompletedEstimatedHours(Double completedEstimatedHours) {
        this.completedEstimatedHours = completedEstimatedHours;
    }

    public Double getCompletedHours() {
        return completedEstimatedHours;
    }

    public void setCompletedHours(Double completedHours) {
        this.completedEstimatedHours = completedHours;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getTotalTaskCount() {
        return totalTasks;
    }

    public void setTotalTaskCount(int totalTaskCount) {
        this.totalTasks = totalTaskCount;
    }

    public Double getTotalEstimatedHours() {
        return totalEstimatedHours;
    }

    public void setTotalEstimatedHours(Double totalEstimatedHours) {
        this.totalEstimatedHours = totalEstimatedHours;
    }

    public Double getTotalLoggedHours() {
        return totalLoggedHours;
    }

    public void setTotalLoggedHours(Double totalLoggedHours) {
        this.totalLoggedHours = totalLoggedHours;
    }
}
