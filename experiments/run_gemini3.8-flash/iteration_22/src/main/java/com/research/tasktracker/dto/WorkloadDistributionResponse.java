package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class WorkloadDistributionResponse {

    private Long projectId;
    private String projectName;
    private int totalTasks;
    private int totalAssignees;
    private Double totalEstimatedHours;
    private Double totalLoggedHours;
    private Double totalRemainingHours;
    private List<AssigneeWorkloadResponse> assigneeWorkloads = new ArrayList<AssigneeWorkloadResponse>();

    public WorkloadDistributionResponse() {
    }

    public WorkloadDistributionResponse(Long projectId, String projectName, int totalTasks, int totalAssignees, Double totalEstimatedHours, Double totalLoggedHours, Double totalRemainingHours, List<AssigneeWorkloadResponse> assigneeWorkloads) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.totalTasks = totalTasks;
        this.totalAssignees = totalAssignees;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
        this.totalRemainingHours = totalRemainingHours;
        if (assigneeWorkloads != null) {
            this.assigneeWorkloads = assigneeWorkloads;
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

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getTotalAssignees() {
        return totalAssignees;
    }

    public void setTotalAssignees(int totalAssignees) {
        this.totalAssignees = totalAssignees;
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

    public List<AssigneeWorkloadResponse> getAssigneeWorkloads() {
        return assigneeWorkloads;
    }

    public void setAssigneeWorkloads(List<AssigneeWorkloadResponse> assigneeWorkloads) {
        this.assigneeWorkloads = assigneeWorkloads != null ? assigneeWorkloads : new ArrayList<AssigneeWorkloadResponse>();
    }
}
