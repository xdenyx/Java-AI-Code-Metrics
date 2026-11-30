package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class ProjectVelocityResponse {

    private Long projectId;
    private String projectName;
    private Double averageVelocity;
    private Double averageVelocityTasks;
    private Double averageVelocityHours;
    private int completedSprintsCount;
    private int totalSprintsCount;
    private List<SprintVelocityResponse> sprintVelocities = new ArrayList<SprintVelocityResponse>();

    public ProjectVelocityResponse() {
    }

    public ProjectVelocityResponse(Long projectId, String projectName, Double averageVelocity, Double averageVelocityTasks, Double averageVelocityHours, int completedSprintsCount, int totalSprintsCount, List<SprintVelocityResponse> sprintVelocities) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.averageVelocity = averageVelocity;
        this.averageVelocityTasks = averageVelocityTasks;
        this.averageVelocityHours = averageVelocityHours;
        this.completedSprintsCount = completedSprintsCount;
        this.totalSprintsCount = totalSprintsCount;
        if (sprintVelocities != null) {
            this.sprintVelocities = sprintVelocities;
        }
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public Double getAverageVelocity() {
        return averageVelocity;
    }

    public void setAverageVelocity(Double averageVelocity) {
        this.averageVelocity = averageVelocity;
    }

    public Double getAverageVelocityTasks() {
        return averageVelocityTasks;
    }

    public void setAverageVelocityTasks(Double averageVelocityTasks) {
        this.averageVelocityTasks = averageVelocityTasks;
    }

    public Double getAverageVelocityHours() {
        return averageVelocityHours;
    }

    public void setAverageVelocityHours(Double averageVelocityHours) {
        this.averageVelocityHours = averageVelocityHours;
    }

    public int getCompletedSprintsCount() {
        return completedSprintsCount;
    }

    public void setCompletedSprintsCount(int completedSprintsCount) {
        this.completedSprintsCount = completedSprintsCount;
    }

    public int getTotalSprintsCount() {
        return totalSprintsCount;
    }

    public void setTotalSprintsCount(int totalSprintsCount) {
        this.totalSprintsCount = totalSprintsCount;
    }

    public List<SprintVelocityResponse> getSprintVelocities() {
        return sprintVelocities;
    }

    public void setSprintVelocities(List<SprintVelocityResponse> sprintVelocities) {
        this.sprintVelocities = sprintVelocities != null ? sprintVelocities : new ArrayList<SprintVelocityResponse>();
    }
}
