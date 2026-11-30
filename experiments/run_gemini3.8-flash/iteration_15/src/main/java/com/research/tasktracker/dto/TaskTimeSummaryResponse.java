package com.research.tasktracker.dto;

public class TaskTimeSummaryResponse {

    private Long taskId;
    private String taskTitle;
    private Double estimatedHours;
    private Double totalLoggedHours;
    private Double remainingHours;
    private int workLogCount;

    public TaskTimeSummaryResponse() {
    }

    public TaskTimeSummaryResponse(Long taskId, String taskTitle, Double estimatedHours, Double totalLoggedHours, Double remainingHours, int workLogCount) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.estimatedHours = estimatedHours;
        this.totalLoggedHours = totalLoggedHours;
        this.remainingHours = remainingHours;
        this.workLogCount = workLogCount;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public void setTaskTitle(String taskTitle) {
        this.taskTitle = taskTitle;
    }

    public Double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(Double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public Double getTotalLoggedHours() {
        return totalLoggedHours;
    }

    public void setTotalLoggedHours(Double totalLoggedHours) {
        this.totalLoggedHours = totalLoggedHours;
    }

    public Double getRemainingHours() {
        return remainingHours;
    }

    public void setRemainingHours(Double remainingHours) {
        this.remainingHours = remainingHours;
    }

    public int getWorkLogCount() {
        return workLogCount;
    }

    public void setWorkLogCount(int workLogCount) {
        this.workLogCount = workLogCount;
    }
}
