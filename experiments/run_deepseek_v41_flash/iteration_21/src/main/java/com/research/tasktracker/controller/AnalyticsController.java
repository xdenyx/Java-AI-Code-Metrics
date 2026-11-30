package com.research.tasktracker.controller;

import com.research.tasktracker.dto.ProjectLeadTimeResponse;
import com.research.tasktracker.dto.ProjectVelocityResponse;
import com.research.tasktracker.dto.ProjectWorkloadResponse;
import com.research.tasktracker.dto.SprintBurndownResponse;
import com.research.tasktracker.service.AnalyticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/api/projects/{projectId}/analytics/velocity")
    public ProjectVelocityResponse projectVelocity(@PathVariable Long projectId) {
        return analyticsService.projectVelocity(projectId);
    }

    @GetMapping("/api/sprints/{sprintId}/analytics/burndown")
    public SprintBurndownResponse sprintBurndown(@PathVariable Long sprintId) {
        return analyticsService.sprintBurndown(sprintId);
    }

    @GetMapping("/api/projects/{projectId}/analytics/lead-time")
    public ProjectLeadTimeResponse projectLeadTime(@PathVariable Long projectId) {
        return analyticsService.projectLeadTime(projectId);
    }

    @GetMapping("/api/projects/{projectId}/analytics/workload")
    public ProjectWorkloadResponse projectWorkload(@PathVariable Long projectId) {
        return analyticsService.projectWorkload(projectId);
    }
}
