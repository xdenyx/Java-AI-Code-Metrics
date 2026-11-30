package com.research.tasktracker.controller;

import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.service.SprintService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
public class SprintController {

    private final SprintService sprintService;

    public SprintController(SprintService sprintService) {
        this.sprintService = sprintService;
    }

    @PostMapping("/api/projects/{projectId}/sprints")
    public ResponseEntity<SprintResponse> createSprint(
            @PathVariable("projectId") Long projectId,
            @Valid @RequestBody SprintRequest request) {
        SprintResponse created = sprintService.createSprint(projectId, request);
        return new ResponseEntity<SprintResponse>(created, HttpStatus.CREATED);
    }

    @GetMapping("/api/projects/{projectId}/sprints")
    public ResponseEntity<List<SprintResponse>> getSprintsByProject(
            @PathVariable("projectId") Long projectId,
            @RequestParam(value = "status", required = false) SprintStatus status) {
        List<SprintResponse> sprints = sprintService.getSprintsByProjectId(projectId, status);
        return ResponseEntity.ok(sprints);
    }

    @GetMapping({"/api/sprints/{sprintId}", "/api/projects/{projectId}/sprints/{sprintId}"})
    public ResponseEntity<SprintResponse> getSprintById(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("sprintId") Long sprintId) {
        SprintResponse sprint = sprintService.getSprintById(sprintId);
        return ResponseEntity.ok(sprint);
    }

    @PutMapping({"/api/sprints/{sprintId}", "/api/projects/{projectId}/sprints/{sprintId}"})
    public ResponseEntity<SprintResponse> updateSprint(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("sprintId") Long sprintId,
            @Valid @RequestBody SprintRequest request) {
        SprintResponse updated = sprintService.updateSprint(sprintId, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping({"/api/sprints/{sprintId}", "/api/projects/{projectId}/sprints/{sprintId}"})
    public ResponseEntity<Void> deleteSprint(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("sprintId") Long sprintId) {
        sprintService.deleteSprint(sprintId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping({"/api/sprints/{sprintId}/start", "/api/projects/{projectId}/sprints/{sprintId}/start"})
    public ResponseEntity<SprintResponse> startSprint(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("sprintId") Long sprintId) {
        SprintResponse started = sprintService.startSprint(sprintId);
        return ResponseEntity.ok(started);
    }

    @PutMapping({"/api/sprints/{sprintId}/start", "/api/projects/{projectId}/sprints/{sprintId}/start"})
    public ResponseEntity<SprintResponse> startSprintPut(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("sprintId") Long sprintId) {
        SprintResponse started = sprintService.startSprint(sprintId);
        return ResponseEntity.ok(started);
    }

    @PostMapping({"/api/sprints/{sprintId}/complete", "/api/projects/{projectId}/sprints/{sprintId}/complete"})
    public ResponseEntity<SprintResponse> completeSprint(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("sprintId") Long sprintId) {
        SprintResponse completed = sprintService.completeSprint(sprintId);
        return ResponseEntity.ok(completed);
    }

    @PutMapping({"/api/sprints/{sprintId}/complete", "/api/projects/{projectId}/sprints/{sprintId}/complete"})
    public ResponseEntity<SprintResponse> completeSprintPut(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("sprintId") Long sprintId) {
        SprintResponse completed = sprintService.completeSprint(sprintId);
        return ResponseEntity.ok(completed);
    }

    @PostMapping({"/api/sprints/{sprintId}/tasks/{taskId}", "/api/tasks/{taskId}/sprints/{sprintId}"})
    public ResponseEntity<TaskResponse> assignTaskToSprint(
            @PathVariable("sprintId") Long sprintId,
            @PathVariable("taskId") Long taskId) {
        TaskResponse response = sprintService.assignTaskToSprint(sprintId, taskId);
        return ResponseEntity.ok(response);
    }

    @PutMapping({"/api/sprints/{sprintId}/tasks/{taskId}", "/api/tasks/{taskId}/sprints/{sprintId}"})
    public ResponseEntity<TaskResponse> assignTaskToSprintPut(
            @PathVariable("sprintId") Long sprintId,
            @PathVariable("taskId") Long taskId) {
        TaskResponse response = sprintService.assignTaskToSprint(sprintId, taskId);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping({"/api/sprints/{sprintId}/tasks/{taskId}", "/api/tasks/{taskId}/sprint"})
    public ResponseEntity<TaskResponse> removeTaskFromSprint(
            @PathVariable("sprintId") Long sprintId,
            @PathVariable("taskId") Long taskId) {
        TaskResponse response = sprintService.removeTaskFromSprint(sprintId, taskId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/api/sprints/{sprintId}/tasks")
    public ResponseEntity<List<TaskResponse>> getTasksInSprint(
            @PathVariable("sprintId") Long sprintId) {
        List<TaskResponse> tasks = sprintService.getTasksInSprint(sprintId);
        return ResponseEntity.ok(tasks);
    }
}
