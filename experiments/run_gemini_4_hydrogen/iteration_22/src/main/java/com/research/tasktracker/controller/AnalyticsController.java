package com.research.tasktracker.controller;

import com.research.tasktracker.dto.LeadTimeAnalyticsResponse;
import com.research.tasktracker.dto.ProjectAnalyticsSummaryResponse;
import com.research.tasktracker.dto.ProjectVelocityResponse;
import com.research.tasktracker.dto.ProjectWorkloadResponse;
import com.research.tasktracker.dto.SprintBurndownResponse;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.service.AnalyticsService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/projects/{projectId}/analytics")
    public ResponseEntity<ProjectAnalyticsSummaryResponse> getProjectAnalyticsSummary(@PathVariable Long projectId) {
        return ResponseEntity.ok(analyticsService.getProjectAnalyticsSummary(projectId));
    }

    @GetMapping("/projects/{projectId}/analytics/velocity")
    public ResponseEntity<ProjectVelocityResponse> getProjectVelocity(
            @PathVariable Long projectId,
            @RequestParam(required = false, defaultValue = "false") boolean includeActive) {
        return ResponseEntity.ok(analyticsService.getProjectVelocity(projectId, includeActive));
    }

    @GetMapping("/sprints/{sprintId}/burndown")
    public ResponseEntity<SprintBurndownResponse> getSprintBurndown(
            @PathVariable Long sprintId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate referenceDate) {
        return ResponseEntity.ok(analyticsService.getSprintBurndown(sprintId, referenceDate));
    }

    @GetMapping("/projects/{projectId}/analytics/lead-time")
    public ResponseEntity<LeadTimeAnalyticsResponse> getProjectLeadTime(
            @PathVariable Long projectId,
            @RequestParam(required = false) Long sprintId,
            @RequestParam(required = false) TaskPriority priority) {
        return ResponseEntity.ok(analyticsService.getProjectLeadTime(projectId, sprintId, priority));
    }

    @GetMapping("/projects/{projectId}/analytics/workload")
    public ResponseEntity<ProjectWorkloadResponse> getProjectWorkload(
            @PathVariable Long projectId,
            @RequestParam(required = false) Long sprintId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate referenceDate) {
        return ResponseEntity.ok(analyticsService.getProjectWorkload(projectId, sprintId, referenceDate));
    }
}