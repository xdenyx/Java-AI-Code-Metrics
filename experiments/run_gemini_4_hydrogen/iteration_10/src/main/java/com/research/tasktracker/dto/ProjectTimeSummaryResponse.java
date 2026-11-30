package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class ProjectTimeSummaryResponse {

    private Long projectId;
    private String projectName;
    private int totalTasks;
    private int tasksWithEstimate;
    private Double totalEstimatedHours;
    private Double totalLoggedHours;
    private Double remainingHours;
    private Double varianceHours;
    private boolean overEstimate;
    private int totalWorkLogCount;
    private List<TaskTimeSummaryResponse> taskSummaries = new ArrayList<>();

    public ProjectTimeSummaryResponse() {
    }

    public ProjectTimeSummaryResponse(
            Long projectId,
            String projectName,
            int totalTasks,
            int tasksWithEstimate,
            Double totalEstimatedHours,
            Double totalLoggedHours,
            Double remainingHours,
            Double varianceHours,
            boolean overEstimate,
            int totalWorkLogCount,
            List<TaskTimeSummaryResponse> taskSummaries) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.totalTasks = totalTasks;
        this.tasksWithEstimate = tasksWithEstimate;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
        this.remainingHours = remainingHours;
        this.varianceHours = varianceHours;
        this.overEstimate = overEstimate;
        this.totalWorkLogCount = totalWorkLogCount;
        this.taskSummaries = taskSummaries != null ? new ArrayList<>(taskSummaries) : new ArrayList<>();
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

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getTasksWithEstimate() {
        return tasksWithEstimate;
    }

    public void setTasksWithEstimate(int tasksWithEstimate) {
        this.tasksWithEstimate = tasksWithEstimate;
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

    public int getTotalWorkLogCount() {
        return totalWorkLogCount;
    }

    public void setTotalWorkLogCount(int totalWorkLogCount) {
        this.totalWorkLogCount = totalWorkLogCount;
    }

    public List<TaskTimeSummaryResponse> getTaskSummaries() {
        return taskSummaries;
    }

    public void setTaskSummaries(List<TaskTimeSummaryResponse> taskSummaries) {
        this.taskSummaries = taskSummaries != null ? new ArrayList<>(taskSummaries) : new ArrayList<>();
    }
}
