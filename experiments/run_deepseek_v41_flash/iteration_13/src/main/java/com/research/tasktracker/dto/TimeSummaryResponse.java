package com.research.tasktracker.dto;

public class TimeSummaryResponse {

    private Long taskId;
    private Long projectId;
    private double estimatedHours;
    private double totalLoggedHours;
    private double remainingHours;
    private boolean overEstimate;

    public TimeSummaryResponse() {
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

    public double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public double getTotalLoggedHours() {
        return totalLoggedHours;
    }

    public void setTotalLoggedHours(double totalLoggedHours) {
        this.totalLoggedHours = totalLoggedHours;
    }

    public double getRemainingHours() {
        return remainingHours;
    }

    public void setRemainingHours(double remainingHours) {
        this.remainingHours = remainingHours;
    }

    public boolean isOverEstimate() {
        return overEstimate;
    }

    public void setOverEstimate(boolean overEstimate) {
        this.overEstimate = overEstimate;
    }
}
