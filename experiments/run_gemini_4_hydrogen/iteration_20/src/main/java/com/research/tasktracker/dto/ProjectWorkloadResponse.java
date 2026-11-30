package com.research.tasktracker.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ProjectWorkloadResponse {

    private Long projectId;
    private String projectName;
    private Long sprintId;
    private LocalDate referenceDate;
    private int totalTasks;
    private int assignedTaskCount;
    private int unassignedTaskCount;
    private double totalEstimatedHours;
    private double totalLoggedHours;
    private double unassignedEstimatedHours;
    private double unassignedLoggedHours;
    private List<AssigneeWorkloadResponse> assignees = new ArrayList<>();

    public ProjectWorkloadResponse() {
    }

    public ProjectWorkloadResponse(
            Long projectId,
            String projectName,
            Long sprintId,
            LocalDate referenceDate,
            int totalTasks,
            int assignedTaskCount,
            int unassignedTaskCount,
            double totalEstimatedHours,
            double totalLoggedHours,
            double unassignedEstimatedHours,
            double unassignedLoggedHours,
            List<AssigneeWorkloadResponse> assignees) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.sprintId = sprintId;
        this.referenceDate = referenceDate;
        this.totalTasks = totalTasks;
        this.assignedTaskCount = assignedTaskCount;
        this.unassignedTaskCount = unassignedTaskCount;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
        this.unassignedEstimatedHours = unassignedEstimatedHours;
        this.unassignedLoggedHours = unassignedLoggedHours;
        this.assignees = assignees != null ? new ArrayList<>(assignees) : new ArrayList<>();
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

    public Long getSprintId() {
        return sprintId;
    }

    public void setSprintId(Long sprintId) {
        this.sprintId = sprintId;
    }

    public LocalDate getReferenceDate() {
        return referenceDate;
    }

    public void setReferenceDate(LocalDate referenceDate) {
        this.referenceDate = referenceDate;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getAssignedTaskCount() {
        return assignedTaskCount;
    }

    public void setAssignedTaskCount(int assignedTaskCount) {
        this.assignedTaskCount = assignedTaskCount;
    }

    public int getUnassignedTaskCount() {
        return unassignedTaskCount;
    }

    public void setUnassignedTaskCount(int unassignedTaskCount) {
        this.unassignedTaskCount = unassignedTaskCount;
    }

    public double getTotalEstimatedHours() {
        return totalEstimatedHours;
    }

    public void setTotalEstimatedHours(double totalEstimatedHours) {
        this.totalEstimatedHours = totalEstimatedHours;
    }

    public double getTotalLoggedHours() {
        return totalLoggedHours;
    }

    public void setTotalLoggedHours(double totalLoggedHours) {
        this.totalLoggedHours = totalLoggedHours;
    }

    public double getUnassignedEstimatedHours() {
        return unassignedEstimatedHours;
    }

    public void setUnassignedEstimatedHours(double unassignedEstimatedHours) {
        this.unassignedEstimatedHours = unassignedEstimatedHours;
    }

    public double getUnassignedLoggedHours() {
        return unassignedLoggedHours;
    }

    public void setUnassignedLoggedHours(double unassignedLoggedHours) {
        this.unassignedLoggedHours = unassignedLoggedHours;
    }

    public List<AssigneeWorkloadResponse> getAssignees() {
        return assignees;
    }

    public void setAssignees(List<AssigneeWorkloadResponse> assignees) {
        this.assignees = assignees != null ? new ArrayList<>(assignees) : new ArrayList<>();
    }
}