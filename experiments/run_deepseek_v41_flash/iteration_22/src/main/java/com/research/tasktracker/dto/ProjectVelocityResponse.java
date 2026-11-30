package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class ProjectVelocityResponse {

    private Long projectId;
    private int completedSprints;
    private int totalCompletedTasks;
    private double averageVelocity;
    private List<SprintVelocity> sprintVelocities = new ArrayList<>();

    public ProjectVelocityResponse() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public int getCompletedSprints() {
        return completedSprints;
    }

    public void setCompletedSprints(int completedSprints) {
        this.completedSprints = completedSprints;
    }

    public int getTotalCompletedTasks() {
        return totalCompletedTasks;
    }

    public void setTotalCompletedTasks(int totalCompletedTasks) {
        this.totalCompletedTasks = totalCompletedTasks;
    }

    public double getAverageVelocity() {
        return averageVelocity;
    }

    public void setAverageVelocity(double averageVelocity) {
        this.averageVelocity = averageVelocity;
    }

    public List<SprintVelocity> getSprintVelocities() {
        return sprintVelocities;
    }

    public void setSprintVelocities(List<SprintVelocity> sprintVelocities) {
        this.sprintVelocities = sprintVelocities == null ? new ArrayList<>() : sprintVelocities;
    }
}
