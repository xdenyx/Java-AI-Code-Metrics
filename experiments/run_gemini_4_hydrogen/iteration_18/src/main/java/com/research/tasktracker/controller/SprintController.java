package com.research.tasktracker.controller;

import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.service.SprintService;
import com.research.tasktracker.service.TaskService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
public class SprintController {

    private final SprintService sprintService;
    private final TaskService taskService;

    public SprintController(SprintService sprintService, TaskService taskService) {
        this.sprintService = sprintService;
        this.taskService = taskService;
    }

    @PostMapping("/projects/{projectId}/sprints")
    public ResponseEntity<SprintResponse> createSprint(
            @PathVariable Long projectId,
            @Valid @RequestBody SprintRequest request) {
        SprintResponse created = sprintService.createSprint(projectId, request);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @GetMapping("/projects/{projectId}/sprints")
    public ResponseEntity<List<SprintResponse>> getSprintsByProject(
            @PathVariable Long projectId,
            @RequestParam(required = false) SprintStatus status) {
        return ResponseEntity.ok(sprintService.getSprintsByProjectId(projectId, status));
    }

    @GetMapping("/projects/{projectId}/backlog")
    public ResponseEntity<List<TaskResponse>> getBacklogTasks(@PathVariable Long projectId) {
        return ResponseEntity.ok(taskService.getBacklogTasks(projectId));
    }

    @GetMapping("/sprints/{sprintId}")
    public ResponseEntity<SprintResponse> getSprintById(@PathVariable Long sprintId) {
        return ResponseEntity.ok(sprintService.getSprintById(sprintId));
    }

    @PutMapping("/sprints/{sprintId}")
    public ResponseEntity<SprintResponse> updateSprint(
            @PathVariable Long sprintId,
            @Valid @RequestBody SprintRequest request) {
        return ResponseEntity.ok(sprintService.updateSprint(sprintId, request));
    }

    @PatchMapping("/sprints/{sprintId}/start")
    public ResponseEntity<SprintResponse> startSprint(@PathVariable Long sprintId) {
        return ResponseEntity.ok(sprintService.startSprint(sprintId));
    }

    @PatchMapping("/sprints/{sprintId}/complete")
    public ResponseEntity<SprintResponse> completeSprint(@PathVariable Long sprintId) {
        return ResponseEntity.ok(sprintService.completeSprint(sprintId));
    }

    @GetMapping("/sprints/{sprintId}/tasks")
    public ResponseEntity<List<TaskResponse>> getTasksBySprint(@PathVariable Long sprintId) {
        return ResponseEntity.ok(taskService.getTasksBySprintId(sprintId));
    }

    @DeleteMapping("/sprints/{sprintId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteSprint(@PathVariable Long sprintId) {
        sprintService.deleteSprint(sprintId);
        return ResponseEntity.noContent().build();
    }
}