package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskStatus;

public class TaskTimeSummaryResponse {

    private Long taskId;
    private Long projectId;
    private String taskTitle;
    private TaskStatus status;
    private Double estimatedHours;
    private Double totalLoggedHours;
    private Double remainingHours;
    private Double varianceHours;
    private boolean overEstimate;
    private int workLogCount;

    public TaskTimeSummaryResponse() {
    }

    public TaskTimeSummaryResponse(
            Long taskId,
            Long projectId,
            String taskTitle,
            TaskStatus status,
            Double estimatedHours,
            Double totalLoggedHours,
            Double remainingHours,
            Double varianceHours,
            boolean overEstimate,
            int workLogCount) {
        this.taskId = taskId;
        this.projectId = projectId;
        this.taskTitle = taskTitle;
        this.status = status;
        this.estimatedHours = estimatedHours;
        this.totalLoggedHours = totalLoggedHours;
        this.remainingHours = remainingHours;
        this.varianceHours = varianceHours;
        this.overEstimate = overEstimate;
        this.workLogCount = workLogCount;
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

    public String getTaskTitle() {
        return taskTitle;
    }

    public void setTaskTitle(String taskTitle) {
        this.taskTitle = taskTitle;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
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

    public Double getVarianceHours() {
        return varianceHours;
    }

    public void setVarianceHours(Double varianceHours) {
        this.varianceHours = varianceHours;
    }

    public boolean isOverEstimate() {
        return overEstimate;
    }

    public void setOverEstimate(boolean overEstimate) {
        this.overEstimate = overEstimate;
    }

    public int getWorkLogCount() {
        return workLogCount;
    }

    public void setWorkLogCount(int workLogCount) {
        this.workLogCount = workLogCount;
    }
}
