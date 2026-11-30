package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PortfolioReportResponse {

    private int totalProjects;
    private int totalTasks;
    private int totalCompletedTasks;
    private int totalOpenTasks;
    private int totalOverdueTasks;
    private Double totalEstimatedHours;
    private Double totalLoggedHours;
    private Double totalRemainingHours;
    private Double overallProgressPercentage;
    private Map<String, Integer> tasksByStatus = new LinkedHashMap<String, Integer>();
    private Map<String, Integer> tasksByPriority = new LinkedHashMap<String, Integer>();
    private List<ProjectPortfolioSummaryResponse> projectSummaries = new ArrayList<ProjectPortfolioSummaryResponse>();

    public PortfolioReportResponse() {
    }

    public int getTotalProjects() {
        return totalProjects;
    }

    public void setTotalProjects(int totalProjects) {
        this.totalProjects = totalProjects;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getTotalCompletedTasks() {
        return totalCompletedTasks;
    }

    public void setTotalCompletedTasks(int totalCompletedTasks) {
        this.totalCompletedTasks = totalCompletedTasks;
    }

    public int getTotalOpenTasks() {
        return totalOpenTasks;
    }

    public void setTotalOpenTasks(int totalOpenTasks) {
        this.totalOpenTasks = totalOpenTasks;
    }

    public int getTotalOverdueTasks() {
        return totalOverdueTasks;
    }

    public void setTotalOverdueTasks(int totalOverdueTasks) {
        this.totalOverdueTasks = totalOverdueTasks;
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

    public Double getTotalRemainingHours() {
        return totalRemainingHours;
    }

    public void setTotalRemainingHours(Double totalRemainingHours) {
        this.totalRemainingHours = totalRemainingHours;
    }

    public Double getOverallProgressPercentage() {
        return overallProgressPercentage;
    }

    public void setOverallProgressPercentage(Double overallProgressPercentage) {
        this.overallProgressPercentage = overallProgressPercentage;
    }

    public Map<String, Integer> getTasksByStatus() {
        return tasksByStatus;
    }

    public void setTasksByStatus(Map<String, Integer> tasksByStatus) {
        this.tasksByStatus = tasksByStatus != null ? tasksByStatus : new LinkedHashMap<String, Integer>();
    }

    public Map<String, Integer> getTasksByPriority() {
        return tasksByPriority;
    }

    public void setTasksByPriority(Map<String, Integer> tasksByPriority) {
        this.tasksByPriority = tasksByPriority != null ? tasksByPriority : new LinkedHashMap<String, Integer>();
    }

    public List<ProjectPortfolioSummaryResponse> getProjectSummaries() {
        return projectSummaries;
    }

    public void setProjectSummaries(List<ProjectPortfolioSummaryResponse> projectSummaries) {
        this.projectSummaries = projectSummaries != null ? projectSummaries : new ArrayList<ProjectPortfolioSummaryResponse>();
    }
}
