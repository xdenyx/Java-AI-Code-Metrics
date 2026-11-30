package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class ProjectVelocityResponse {

    private Long projectId;
    private String projectName;
    private int completedSprintCount;
    private int totalCompletedTasks;
    private double totalCompletedEstimatedHours;
    private double averageTasksPerSprint;
    private double averageEstimatedHoursPerSprint;
    private List<SprintVelocityItemResponse> sprints = new ArrayList<>();

    public ProjectVelocityResponse() {
    }

    public ProjectVelocityResponse(
            Long projectId,
            String projectName,
            int completedSprintCount,
            int totalCompletedTasks,
            double totalCompletedEstimatedHours,
            double averageTasksPerSprint,
            double averageEstimatedHoursPerSprint,
            List<SprintVelocityItemResponse> sprints) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.completedSprintCount = completedSprintCount;
        this.totalCompletedTasks = totalCompletedTasks;
        this.totalCompletedEstimatedHours = totalCompletedEstimatedHours;
        this.averageTasksPerSprint = averageTasksPerSprint;
        this.averageEstimatedHoursPerSprint = averageEstimatedHoursPerSprint;
        this.sprints = sprints != null ? new ArrayList<>(sprints) : new ArrayList<>();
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

    public int getCompletedSprintCount() {
        return completedSprintCount;
    }

    public void setCompletedSprintCount(int completedSprintCount) {
        this.completedSprintCount = completedSprintCount;
    }

    public int getTotalCompletedTasks() {
        return totalCompletedTasks;
    }

    public void setTotalCompletedTasks(int totalCompletedTasks) {
        this.totalCompletedTasks = totalCompletedTasks;
    }

    public double getTotalCompletedEstimatedHours() {
        return totalCompletedEstimatedHours;
    }

    public void setTotalCompletedEstimatedHours(double totalCompletedEstimatedHours) {
        this.totalCompletedEstimatedHours = totalCompletedEstimatedHours;
    }

    public double getAverageTasksPerSprint() {
        return averageTasksPerSprint;
    }

    public void setAverageTasksPerSprint(double averageTasksPerSprint) {
        this.averageTasksPerSprint = averageTasksPerSprint;
    }

    public double getAverageEstimatedHoursPerSprint() {
        return averageEstimatedHoursPerSprint;
    }

    public void setAverageEstimatedHoursPerSprint(double averageEstimatedHoursPerSprint) {
        this.averageEstimatedHoursPerSprint = averageEstimatedHoursPerSprint;
    }

    public List<SprintVelocityItemResponse> getSprints() {
        return sprints;
    }

    public void setSprints(List<SprintVelocityItemResponse> sprints) {
        this.sprints = sprints != null ? new ArrayList<>(sprints) : new ArrayList<>();
    }
}