package com.research.tasktracker.controller;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.LabelUsageResponse;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class LabelController {

    private final LabelService labelService;

    public LabelController(LabelService labelService) {
        this.labelService = labelService;
    }

    @PostMapping("/api/projects/{projectId}/labels")
    public ResponseEntity<LabelResponse> createLabel(@PathVariable Long projectId,
                                                     @Valid @RequestBody LabelRequest request) {
        LabelResponse created = labelService.create(projectId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/projects/{projectId}/labels")
    public List<LabelResponse> listLabels(@PathVariable Long projectId) {
        return labelService.findByProject(projectId);
    }

    @GetMapping("/api/labels/{id}")
    public LabelResponse getLabel(@PathVariable Long id) {
        return labelService.findById(id);
    }

    @PutMapping("/api/labels/{id}")
    public LabelResponse updateLabel(@PathVariable Long id,
                                     @Valid @RequestBody LabelRequest request) {
        return labelService.update(id, request);
    }

    @DeleteMapping("/api/labels/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLabel(@PathVariable Long id) {
        labelService.delete(id);
    }

    @GetMapping("/api/projects/{projectId}/labels/usage")
    public List<LabelUsageResponse> labelUsageForProject(@PathVariable Long projectId) {
        return labelService.usageForProject(projectId);
    }

    @GetMapping("/api/labels/{id}/usage")
    public LabelUsageResponse labelUsage(@PathVariable Long id) {
        return labelService.usageForLabel(id);
    }
}
