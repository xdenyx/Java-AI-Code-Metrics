package com.research.tasktracker.dto;

public class AnalyticsWorkloadDto {

    private String assigneeEmail;
    private long assignedTasksCount;
    private double totalEstimatedHours;
    private double totalLoggedHours;

    public AnalyticsWorkloadDto() {
    }

    public AnalyticsWorkloadDto(String assigneeEmail, long assignedTasksCount, double totalEstimatedHours, double totalLoggedHours) {
        this.assigneeEmail = assigneeEmail;
        this.assignedTasksCount = assignedTasksCount;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public long getAssignedTasksCount() {
        return assignedTasksCount;
    }

    public void setAssignedTasksCount(long assignedTasksCount) {
        this.assignedTasksCount = assignedTasksCount;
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
}
