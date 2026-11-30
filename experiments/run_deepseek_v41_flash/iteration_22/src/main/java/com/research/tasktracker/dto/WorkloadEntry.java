package com.research.tasktracker.dto;

public class WorkloadEntry {

    private String assigneeEmail;
    private long taskCount;
    private long openTaskCount;
    private double estimatedHours;
    private double loggedHours;

    public WorkloadEntry() {
    }

    public WorkloadEntry(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public long getTaskCount() {
        return taskCount;
    }

    public void setTaskCount(long taskCount) {
        this.taskCount = taskCount;
    }

    public long getOpenTaskCount() {
        return openTaskCount;
    }

    public void setOpenTaskCount(long openTaskCount) {
        this.openTaskCount = openTaskCount;
    }

    public double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public double getLoggedHours() {
        return loggedHours;
    }

    public void setLoggedHours(double loggedHours) {
        this.loggedHours = loggedHours;
    }
}
