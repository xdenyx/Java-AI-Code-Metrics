package com.research.tasktracker.dto;

public class WorkloadEntry {

    private String assignee;
    private int openTasks;
    private int doneTasks;
    private int totalTasks;
    private double remainingEstimatedHours;

    public WorkloadEntry() {
    }

    public String getAssignee() {
        return assignee;
    }

    public void setAssignee(String assignee) {
        this.assignee = assignee;
    }

    public int getOpenTasks() {
        return openTasks;
    }

    public void setOpenTasks(int openTasks) {
        this.openTasks = openTasks;
    }

    public int getDoneTasks() {
        return doneTasks;
    }

    public void setDoneTasks(int doneTasks) {
        this.doneTasks = doneTasks;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public double getRemainingEstimatedHours() {
        return remainingEstimatedHours;
    }

    public void setRemainingEstimatedHours(double remainingEstimatedHours) {
        this.remainingEstimatedHours = remainingEstimatedHours;
    }
}