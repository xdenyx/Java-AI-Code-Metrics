package com.research.tasktracker.controller;

import com.research.tasktracker.dto.LeadTimeResponse;
import com.research.tasktracker.dto.ProjectAnalyticsSummaryResponse;
import com.research.tasktracker.dto.ProjectVelocityResponse;
import com.research.tasktracker.dto.SprintBurndownResponse;
import com.research.tasktracker.dto.WorkloadDistributionResponse;
import com.research.tasktracker.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping({"/api/projects/{projectId}/analytics/velocity", "/api/projects/{projectId}/velocity", "/api/analytics/projects/{projectId}/velocity"})
    public ResponseEntity<ProjectVelocityResponse> getProjectVelocity(
            @PathVariable("projectId") Long projectId) {
        ProjectVelocityResponse response = analyticsService.getProjectVelocity(projectId);
        return ResponseEntity.ok(response);
    }

    @GetMapping({"/api/sprints/{sprintId}/analytics/burndown", "/api/sprints/{sprintId}/burndown", "/api/projects/{projectId}/sprints/{sprintId}/burndown", "/api/projects/{projectId}/sprints/{sprintId}/analytics/burndown", "/api/analytics/sprints/{sprintId}/burndown"})
    public ResponseEntity<SprintBurndownResponse> getSprintBurndown(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("sprintId") Long sprintId) {
        SprintBurndownResponse response = analyticsService.getSprintBurndown(projectId, sprintId);
        return ResponseEntity.ok(response);
    }

    @GetMapping({"/api/projects/{projectId}/analytics/lead-time", "/api/projects/{projectId}/lead-time", "/api/analytics/projects/{projectId}/lead-time"})
    public ResponseEntity<LeadTimeResponse> getProjectLeadTime(
            @PathVariable("projectId") Long projectId) {
        LeadTimeResponse response = analyticsService.getProjectLeadTime(projectId);
        return ResponseEntity.ok(response);
    }

    @GetMapping({"/api/projects/{projectId}/analytics/workload", "/api/projects/{projectId}/workload", "/api/analytics/projects/{projectId}/workload"})
    public ResponseEntity<WorkloadDistributionResponse> getProjectWorkload(
            @PathVariable("projectId") Long projectId) {
        WorkloadDistributionResponse response = analyticsService.getProjectWorkload(projectId);
        return ResponseEntity.ok(response);
    }

    @GetMapping({"/api/projects/{projectId}/analytics", "/api/projects/{projectId}/analytics/summary", "/api/analytics/projects/{projectId}"})
    public ResponseEntity<ProjectAnalyticsSummaryResponse> getProjectAnalyticsSummary(
            @PathVariable("projectId") Long projectId) {
        ProjectAnalyticsSummaryResponse response = analyticsService.getProjectAnalyticsSummary(projectId);
        return ResponseEntity.ok(response);
    }
}
