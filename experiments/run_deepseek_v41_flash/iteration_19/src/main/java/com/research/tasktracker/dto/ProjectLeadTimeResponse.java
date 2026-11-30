package com.research.tasktracker.dto;

public class ProjectLeadTimeResponse {

    private Long projectId;
    private int completedTaskCount;
    private double averageLeadTimeHours;
    private double minLeadTimeHours;
    private double maxLeadTimeHours;

    public ProjectLeadTimeResponse() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public int getCompletedTaskCount() {
        return completedTaskCount;
    }

    public void setCompletedTaskCount(int completedTaskCount) {
        this.completedTaskCount = completedTaskCount;
    }

    public double getAverageLeadTimeHours() {
        return averageLeadTimeHours;
    }

    public void setAverageLeadTimeHours(double averageLeadTimeHours) {
        this.averageLeadTimeHours = averageLeadTimeHours;
    }

    public double getMinLeadTimeHours() {
        return minLeadTimeHours;
    }

    public void setMinLeadTimeHours(double minLeadTimeHours) {
        this.minLeadTimeHours = minLeadTimeHours;
    }

    public double getMaxLeadTimeHours() {
        return maxLeadTimeHours;
    }

    public void setMaxLeadTimeHours(double maxLeadTimeHours) {
        this.maxLeadTimeHours = maxLeadTimeHours;
    }
}
