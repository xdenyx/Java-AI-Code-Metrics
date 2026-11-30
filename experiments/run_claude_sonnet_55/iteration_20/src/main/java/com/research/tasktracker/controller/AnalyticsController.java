package com.research.tasktracker.controller;

import com.research.tasktracker.dto.BurndownResponse;
import com.research.tasktracker.dto.LeadTimeResponse;
import com.research.tasktracker.dto.VelocityResponse;
import com.research.tasktracker.dto.WorkloadEntry;
import com.research.tasktracker.service.AnalyticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/projects/{projectId}/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/velocity")
    public VelocityResponse velocity(@PathVariable Long projectId) {
        return analyticsService.velocity(projectId);
    }

    @GetMapping("/sprints/{sprintId}/burndown")
    public BurndownResponse burndown(@PathVariable Long projectId, @PathVariable Long sprintId) {
        return analyticsService.burndown(projectId, sprintId);
    }

    @GetMapping("/lead-time")
    public LeadTimeResponse leadTime(@PathVariable Long projectId) {
        return analyticsService.leadTime(projectId);
    }

    @GetMapping("/workload")
    public List<WorkloadEntry> workload(@PathVariable Long projectId) {
        return analyticsService.workload(projectId);
    }
}