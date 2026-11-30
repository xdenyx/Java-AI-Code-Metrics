package com.research.tasktracker.dto;

public class AssigneeWorkloadResponse {

    private String assigneeEmail;
    private String assigneeName;
    private int totalTasks;
    private int backlogCount;
    private int todoCount;
    private int inProgressCount;
    private int inReviewCount;
    private int blockedCount;
    private int doneCount;
    private int archivedCount;
    private int activeTaskCount;
    private int overdueCount;
    private double totalEstimatedHours;
    private double totalLoggedHours;
    private double workloadSharePercentage;

    public AssigneeWorkloadResponse() {
    }

    public AssigneeWorkloadResponse(
            String assigneeEmail,
            String assigneeName,
            int totalTasks,
            int backlogCount,
            int todoCount,
            int inProgressCount,
            int inReviewCount,
            int blockedCount,
            int doneCount,
            int archivedCount,
            int activeTaskCount,
            int overdueCount,
            double totalEstimatedHours,
            double totalLoggedHours,
            double workloadSharePercentage) {
        this.assigneeEmail = assigneeEmail;
        this.assigneeName = assigneeName;
        this.totalTasks = totalTasks;
        this.backlogCount = backlogCount;
        this.todoCount = todoCount;
        this.inProgressCount = inProgressCount;
        this.inReviewCount = inReviewCount;
        this.blockedCount = blockedCount;
        this.doneCount = doneCount;
        this.archivedCount = archivedCount;
        this.activeTaskCount = activeTaskCount;
        this.overdueCount = overdueCount;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
        this.workloadSharePercentage = workloadSharePercentage;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public String getAssigneeName() {
        return assigneeName;
    }

    public void setAssigneeName(String assigneeName) {
        this.assigneeName = assigneeName;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getBacklogCount() {
        return backlogCount;
    }

    public void setBacklogCount(int backlogCount) {
        this.backlogCount = backlogCount;
    }

    public int getTodoCount() {
        return todoCount;
    }

    public void setTodoCount(int todoCount) {
        this.todoCount = todoCount;
    }

    public int getInProgressCount() {
        return inProgressCount;
    }

    public void setInProgressCount(int inProgressCount) {
        this.inProgressCount = inProgressCount;
    }

    public int getInReviewCount() {
        return inReviewCount;
    }

    public void setInReviewCount(int inReviewCount) {
        this.inReviewCount = inReviewCount;
    }

    public int getBlockedCount() {
        return blockedCount;
    }

    public void setBlockedCount(int blockedCount) {
        this.blockedCount = blockedCount;
    }

    public int getDoneCount() {
        return doneCount;
    }

    public void setDoneCount(int doneCount) {
        this.doneCount = doneCount;
    }

    public int getArchivedCount() {
        return archivedCount;
    }

    public void setArchivedCount(int archivedCount) {
        this.archivedCount = archivedCount;
    }

    public int getActiveTaskCount() {
        return activeTaskCount;
    }

    public void setActiveTaskCount(int activeTaskCount) {
        this.activeTaskCount = activeTaskCount;
    }

    public int getOverdueCount() {
        return overdueCount;
    }

    public void setOverdueCount(int overdueCount) {
        this.overdueCount = overdueCount;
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

    public double getWorkloadSharePercentage() {
        return workloadSharePercentage;
    }

    public void setWorkloadSharePercentage(double workloadSharePercentage) {
        this.workloadSharePercentage = workloadSharePercentage;
    }
}