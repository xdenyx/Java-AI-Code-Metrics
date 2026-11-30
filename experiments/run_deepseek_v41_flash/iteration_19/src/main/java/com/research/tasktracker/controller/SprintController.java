package com.research.tasktracker.controller;

import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class SprintController {

    private final SprintService sprintService;

    public SprintController(SprintService sprintService) {
        this.sprintService = sprintService;
    }

    @PostMapping("/api/projects/{projectId}/sprints")
    public ResponseEntity<SprintResponse> createSprint(@PathVariable Long projectId,
                                                       @Valid @RequestBody SprintRequest request) {
        SprintResponse created = sprintService.create(projectId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/projects/{projectId}/sprints")
    public List<SprintResponse> listSprints(@PathVariable Long projectId) {
        return sprintService.findByProject(projectId);
    }

    @GetMapping("/api/sprints/{id}")
    public SprintResponse getSprint(@PathVariable Long id) {
        return sprintService.findById(id);
    }

    @PutMapping("/api/sprints/{id}")
    public SprintResponse updateSprint(@PathVariable Long id,
                                       @Valid @RequestBody SprintRequest request) {
        return sprintService.update(id, request);
    }

    @DeleteMapping("/api/sprints/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSprint(@PathVariable Long id) {
        sprintService.delete(id);
    }

    @PostMapping("/api/sprints/{id}/activate")
    public SprintResponse activateSprint(@PathVariable Long id) {
        return sprintService.activate(id);
    }

    @PostMapping("/api/sprints/{id}/complete")
    public SprintResponse completeSprint(@PathVariable Long id) {
        return sprintService.complete(id);
    }

    @PostMapping("/api/sprints/{sprintId}/tasks/{taskId}")
    public SprintResponse assignTask(@PathVariable Long sprintId, @PathVariable Long taskId) {
        return sprintService.assignTask(sprintId, taskId);
    }

    @DeleteMapping("/api/sprints/{sprintId}/tasks/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeTask(@PathVariable Long sprintId, @PathVariable Long taskId) {
        sprintService.removeTask(sprintId, taskId);
    }
}
