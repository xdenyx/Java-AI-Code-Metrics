package com.research.tasktracker.dto;

public class ProjectAnalyticsSummaryResponse {

    private Long projectId;
    private String projectName;
    private ProjectVelocityResponse velocity;
    private LeadTimeAnalyticsResponse leadTime;
    private ProjectWorkloadResponse workload;

    public ProjectAnalyticsSummaryResponse() {
    }

    public ProjectAnalyticsSummaryResponse(
            Long projectId,
            String projectName,
            ProjectVelocityResponse velocity,
            LeadTimeAnalyticsResponse leadTime,
            ProjectWorkloadResponse workload) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.velocity = velocity;
        this.leadTime = leadTime;
        this.workload = workload;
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

    public ProjectVelocityResponse getVelocity() {
        return velocity;
    }

    public void setVelocity(ProjectVelocityResponse velocity) {
        this.velocity = velocity;
    }

    public LeadTimeAnalyticsResponse getLeadTime() {
        return leadTime;
    }

    public void setLeadTime(LeadTimeAnalyticsResponse leadTime) {
        this.leadTime = leadTime;
    }

    public ProjectWorkloadResponse getWorkload() {
        return workload;
    }

    public void setWorkload(ProjectWorkloadResponse workload) {
        this.workload = workload;
    }
}