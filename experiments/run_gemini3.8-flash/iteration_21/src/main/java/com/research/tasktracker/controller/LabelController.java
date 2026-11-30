package com.research.tasktracker.controller;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.LabelStatsResponse;
import com.research.tasktracker.dto.TaskLabelRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.service.LabelService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
public class LabelController {

    private final LabelService labelService;

    public LabelController(LabelService labelService) {
        this.labelService = labelService;
    }

    @PostMapping("/api/projects/{projectId}/labels")
    public ResponseEntity<LabelResponse> createLabel(
            @PathVariable("projectId") Long projectId,
            @Valid @RequestBody LabelRequest request) {
        LabelResponse created = labelService.createLabel(projectId, request);
        return new ResponseEntity<LabelResponse>(created, HttpStatus.CREATED);
    }

    @GetMapping("/api/projects/{projectId}/labels")
    public ResponseEntity<List<LabelResponse>> getLabelsByProjectId(
            @PathVariable("projectId") Long projectId) {
        List<LabelResponse> labels = labelService.getLabelsByProjectId(projectId);
        return ResponseEntity.ok(labels);
    }

    @GetMapping({"/api/labels/{labelId}", "/api/projects/{projectId}/labels/{labelId}"})
    public ResponseEntity<LabelResponse> getLabelById(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("labelId") Long labelId) {
        LabelResponse label = labelService.getLabelById(projectId, labelId);
        return ResponseEntity.ok(label);
    }

    @PutMapping({"/api/labels/{labelId}", "/api/projects/{projectId}/labels/{labelId}"})
    public ResponseEntity<LabelResponse> updateLabel(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("labelId") Long labelId,
            @Valid @RequestBody LabelRequest request) {
        LabelResponse updated = labelService.updateLabel(labelId, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping({"/api/labels/{labelId}", "/api/projects/{projectId}/labels/{labelId}"})
    public ResponseEntity<Void> deleteLabel(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("labelId") Long labelId) {
        labelService.deleteLabel(labelId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping({"/api/projects/{projectId}/labels/stats", "/api/projects/{projectId}/labels/statistics", "/api/projects/{projectId}/label-stats"})
    public ResponseEntity<List<LabelStatsResponse>> getLabelStats(
            @PathVariable("projectId") Long projectId) {
        List<LabelStatsResponse> stats = labelService.getLabelUsageStats(projectId);
        return ResponseEntity.ok(stats);
    }

    @PostMapping({"/api/tasks/{taskId}/labels/{labelId}", "/api/tasks/{taskId}/tags/{labelId}"})
    public ResponseEntity<TaskResponse> addLabelToTask(
            @PathVariable("taskId") Long taskId,
            @PathVariable("labelId") Long labelId) {
        TaskResponse response = labelService.addLabelToTask(taskId, labelId, null);
        return ResponseEntity.ok(response);
    }

    @PostMapping({"/api/tasks/{taskId}/labels", "/api/tasks/{taskId}/tags"})
    public ResponseEntity<TaskResponse> addLabelToTaskBody(
            @PathVariable("taskId") Long taskId,
            @RequestBody TaskLabelRequest request) {
        TaskResponse response = labelService.addLabelToTask(taskId, request.getLabelId(), request.getLabelName());
        return ResponseEntity.ok(response);
    }

    @DeleteMapping({"/api/tasks/{taskId}/labels/{labelId}", "/api/tasks/{taskId}/tags/{labelId}"})
    public ResponseEntity<TaskResponse> removeLabelFromTask(
            @PathVariable("taskId") Long taskId,
            @PathVariable("labelId") Long labelId) {
        TaskResponse response = labelService.removeLabelFromTask(taskId, labelId);
        return ResponseEntity.ok(response);
    }

    @GetMapping({"/api/tasks/{taskId}/labels", "/api/tasks/{taskId}/tags"})
    public ResponseEntity<List<LabelResponse>> getTaskLabels(
            @PathVariable("taskId") Long taskId) {
        List<LabelResponse> labels = labelService.getTaskLabels(taskId);
        return ResponseEntity.ok(labels);
    }
}
