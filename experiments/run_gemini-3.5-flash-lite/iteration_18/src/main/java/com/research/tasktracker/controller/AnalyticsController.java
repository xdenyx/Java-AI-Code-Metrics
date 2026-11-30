package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AnalyticsBurndownPointDto;
import com.research.tasktracker.dto.ProjectAnalyticsDto;
import com.research.tasktracker.service.AnalyticsService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/projects/{projectId}/analytics")
    public ResponseEntity<ProjectAnalyticsDto> getProjectAnalytics(@PathVariable Long projectId) {
        try {
            ProjectAnalyticsDto analytics = analyticsService.getProjectAnalytics(projectId);
            return ResponseEntity.ok(analytics);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @GetMapping("/sprints/{sprintId}/burndown")
    public ResponseEntity<List<AnalyticsBurndownPointDto>> getSprintBurndown(@PathVariable Long sprintId) {
        try {
            List<AnalyticsBurndownPointDto> burndown = analyticsService.getSprintBurndown(sprintId);
            return ResponseEntity.ok(burndown);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
