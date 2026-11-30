package com.research.tasktracker.controller;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.ProjectLabelStatsResponse;
import com.research.tasktracker.service.LabelService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
public class LabelController {

    private final LabelService labelService;

    public LabelController(LabelService labelService) {
        this.labelService = labelService;
    }

    @PostMapping("/projects/{projectId}/labels")
    public ResponseEntity<LabelResponse> createLabel(
            @PathVariable Long projectId,
            @Valid @RequestBody LabelRequest request) {
        LabelResponse created = labelService.createLabel(projectId, request);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @GetMapping("/projects/{projectId}/labels")
    public ResponseEntity<List<LabelResponse>> getLabelsByProject(@PathVariable Long projectId) {
        return ResponseEntity.ok(labelService.getLabelsByProjectId(projectId));
    }

    @GetMapping("/projects/{projectId}/labels/stats")
    public ResponseEntity<ProjectLabelStatsResponse> getProjectLabelStats(@PathVariable Long projectId) {
        return ResponseEntity.ok(labelService.getProjectLabelStats(projectId));
    }

    @GetMapping("/labels/{labelId}")
    public ResponseEntity<LabelResponse> getLabelById(@PathVariable Long labelId) {
        return ResponseEntity.ok(labelService.getLabelById(labelId));
    }

    @PutMapping("/labels/{labelId}")
    public ResponseEntity<LabelResponse> updateLabel(
            @PathVariable Long labelId,
            @Valid @RequestBody LabelRequest request) {
        return ResponseEntity.ok(labelService.updateLabel(labelId, request));
    }

    @DeleteMapping("/labels/{labelId}")
    public ResponseEntity<Void> deleteLabel(@PathVariable Long labelId) {
        labelService.deleteLabel(labelId);
        return ResponseEntity.noContent().build();
    }
}
