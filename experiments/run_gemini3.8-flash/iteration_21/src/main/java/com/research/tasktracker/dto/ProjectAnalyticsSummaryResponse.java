package com.research.tasktracker.dto;

public class ProjectAnalyticsSummaryResponse {

    private Long projectId;
    private String projectName;
    private ProjectVelocityResponse velocity;
    private LeadTimeResponse leadTime;
    private WorkloadDistributionResponse workload;

    public ProjectAnalyticsSummaryResponse() {
    }

    public ProjectAnalyticsSummaryResponse(Long projectId, String projectName, ProjectVelocityResponse velocity, LeadTimeResponse leadTime, WorkloadDistributionResponse workload) {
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

    public LeadTimeResponse getLeadTime() {
        return leadTime;
    }

    public void setLeadTime(LeadTimeResponse leadTime) {
        this.leadTime = leadTime;
    }

    public WorkloadDistributionResponse getWorkload() {
        return workload;
    }

    public void setWorkload(WorkloadDistributionResponse workload) {
        this.workload = workload;
    }
}
