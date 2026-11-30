package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class ProjectTimeSummaryResponse {

    private Long projectId;
    private String projectName;
    private Double totalEstimatedHours;
    private Double totalLoggedHours;
    private Double remainingHours;
    private List<TaskTimeSummaryResponse> taskSummaries = new ArrayList<TaskTimeSummaryResponse>();

    public ProjectTimeSummaryResponse() {
    }

    public ProjectTimeSummaryResponse(Long projectId, String projectName, Double totalEstimatedHours, Double totalLoggedHours, Double remainingHours, List<TaskTimeSummaryResponse> taskSummaries) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
        this.remainingHours = remainingHours;
        if (taskSummaries != null) {
            this.taskSummaries = taskSummaries;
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

    public List<TaskTimeSummaryResponse> getTaskSummaries() {
        return taskSummaries;
    }

    public void setTaskSummaries(List<TaskTimeSummaryResponse> taskSummaries) {
        this.taskSummaries = taskSummaries != null ? taskSummaries : new ArrayList<TaskTimeSummaryResponse>();
    }
}
