package com.research.tasktracker.dto;

public class PortfolioProjectSummaryResponse {

    private Long projectId;
    private String projectName;
    private String ownerEmail;
    private boolean archived;
    private int totalTasks;
    private int todoTasks;
    private int inProgressTasks;
    private int inReviewTasks;
    private int blockedTasks;
    private int doneTasks;
    private int overdueTasks;
    private int slaBreachedTasks;
    private double completionRatePercentage;
    private double totalEstimatedHours;
    private double totalLoggedHours;
    private int totalSprints;
    private int activeSprints;
    private int completedSprints;
    private int totalLabels;

    public PortfolioProjectSummaryResponse() {
    }

    public PortfolioProjectSummaryResponse(
            Long projectId,
            String projectName,
            String ownerEmail,
            boolean archived,
            int totalTasks,
            int todoTasks,
            int inProgressTasks,
            int inReviewTasks,
            int blockedTasks,
            int doneTasks,
            int overdueTasks,
            int slaBreachedTasks,
            double completionRatePercentage,
            double totalEstimatedHours,
            double totalLoggedHours,
            int totalSprints,
            int activeSprints,
            int completedSprints,
            int totalLabels) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.ownerEmail = ownerEmail;
        this.archived = archived;
        this.totalTasks = totalTasks;
        this.todoTasks = todoTasks;
        this.inProgressTasks = inProgressTasks;
        this.inReviewTasks = inReviewTasks;
        this.blockedTasks = blockedTasks;
        this.doneTasks = doneTasks;
        this.overdueTasks = overdueTasks;
        this.slaBreachedTasks = slaBreachedTasks;
        this.completionRatePercentage = completionRatePercentage;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
        this.totalSprints = totalSprints;
        this.activeSprints = activeSprints;
        this.completedSprints = completedSprints;
        this.totalLabels = totalLabels;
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

    public String getOwnerEmail() {
        return ownerEmail;
    }

    public void setOwnerEmail(String ownerEmail) {
        this.ownerEmail = ownerEmail;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getTodoTasks() {
        return todoTasks;
    }

    public void setTodoTasks(int todoTasks) {
        this.todoTasks = todoTasks;
    }

    public int getInProgressTasks() {
        return inProgressTasks;
    }

    public void setInProgressTasks(int inProgressTasks) {
        this.inProgressTasks = inProgressTasks;
    }

    public int getInReviewTasks() {
        return inReviewTasks;
    }

    public void setInReviewTasks(int inReviewTasks) {
        this.inReviewTasks = inReviewTasks;
    }

    public int getBlockedTasks() {
        return blockedTasks;
    }

    public void setBlockedTasks(int blockedTasks) {
        this.blockedTasks = blockedTasks;
    }

    public int getDoneTasks() {
        return doneTasks;
    }

    public void setDoneTasks(int doneTasks) {
        this.doneTasks = doneTasks;
    }

    public int getOverdueTasks() {
        return overdueTasks;
    }

    public void setOverdueTasks(int overdueTasks) {
        this.overdueTasks = overdueTasks;
    }

    public int getSlaBreachedTasks() {
        return slaBreachedTasks;
    }

    public void setSlaBreachedTasks(int slaBreachedTasks) {
        this.slaBreachedTasks = slaBreachedTasks;
    }

    public double getCompletionRatePercentage() {
        return completionRatePercentage;
    }

    public void setCompletionRatePercentage(double completionRatePercentage) {
        this.completionRatePercentage = completionRatePercentage;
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

    public int getTotalSprints() {
        return totalSprints;
    }

    public void setTotalSprints(int totalSprints) {
        this.totalSprints = totalSprints;
    }

    public int getActiveSprints() {
        return activeSprints;
    }

    public void setActiveSprints(int activeSprints) {
        this.activeSprints = activeSprints;
    }

    public int getCompletedSprints() {
        return completedSprints;
    }

    public void setCompletedSprints(int completedSprints) {
        this.completedSprints = completedSprints;
    }

    public int getTotalLabels() {
        return totalLabels;
    }

    public void setTotalLabels(int totalLabels) {
        this.totalLabels = totalLabels;
    }
}
