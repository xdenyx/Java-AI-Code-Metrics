package com.research.tasktracker.controller;

import com.research.tasktracker.dto.ProjectImportRequest;
import com.research.tasktracker.dto.ProjectImportResponse;
import com.research.tasktracker.dto.ProjectSnapshotResponse;
import com.research.tasktracker.service.ProjectExportImportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
public class ProjectExportImportController {

    private final ProjectExportImportService projectExportImportService;

    public ProjectExportImportController(ProjectExportImportService projectExportImportService) {
        this.projectExportImportService = projectExportImportService;
    }

    @GetMapping("/{projectId}/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<ProjectSnapshotResponse> exportProject(@PathVariable Long projectId) {
        return ResponseEntity.ok(projectExportImportService.exportProject(projectId));
    }

    @PostMapping("/import")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProjectImportResponse> importProject(@Valid @RequestBody ProjectImportRequest request) {
        ProjectImportResponse response = projectExportImportService.importProject(request);
        HttpStatus status = "CREATED".equals(response.getOutcome()) || "DUPLICATED".equals(response.getOutcome())
                ? HttpStatus.CREATED
                : HttpStatus.OK;
        return new ResponseEntity<>(response, status);
    }
}
