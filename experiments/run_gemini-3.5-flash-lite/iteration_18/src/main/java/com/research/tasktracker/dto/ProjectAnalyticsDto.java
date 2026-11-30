package com.research.tasktracker.dto;

import java.util.List;

public class ProjectAnalyticsDto {

    private Long projectId;
    private double averageVelocity;
    private double averageLeadTimeDays;
    private List<AnalyticsWorkloadDto> workloadDistribution;

    public ProjectAnalyticsDto() {
    }

    public ProjectAnalyticsDto(Long projectId, double averageVelocity, double averageLeadTimeDays, List<AnalyticsWorkloadDto> workloadDistribution) {
        this.projectId = projectId;
        this.averageVelocity = averageVelocity;
        this.averageLeadTimeDays = averageLeadTimeDays;
        this.workloadDistribution = workloadDistribution;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public double getAverageVelocity() {
        return averageVelocity;
    }

    public void setAverageVelocity(double averageVelocity) {
        this.averageVelocity = averageVelocity;
    }

    public double getAverageLeadTimeDays() {
        return averageLeadTimeDays;
    }

    public void setAverageLeadTimeDays(double averageLeadTimeDays) {
        this.averageLeadTimeDays = averageLeadTimeDays;
    }

    public List<AnalyticsWorkloadDto> getWorkloadDistribution() {
        return workloadDistribution;
    }

    public void setWorkloadDistribution(List<AnalyticsWorkloadDto> workloadDistribution) {
        this.workloadDistribution = workloadDistribution;
    }
}
