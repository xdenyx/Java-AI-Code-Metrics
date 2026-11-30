package com.research.tasktracker.controller;

import com.research.tasktracker.dto.ImportProjectRequest;
import com.research.tasktracker.dto.ImportResult;
import com.research.tasktracker.dto.ProjectSnapshot;
import com.research.tasktracker.service.ExportImportService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ExportImportController {

    private final ExportImportService exportImportService;

    public ExportImportController(ExportImportService exportImportService) {
        this.exportImportService = exportImportService;
    }

    @GetMapping("/api/projects/{projectId}/export")
    public ProjectSnapshot exportProject(@PathVariable Long projectId) {
        return exportImportService.exportProject(projectId);
    }

    @PostMapping("/api/projects/import")
    public ResponseEntity<ImportResult> importProject(@Valid @RequestBody ImportProjectRequest request) {
        ImportResult result = exportImportService.importProject(request);
        return ResponseEntity.ok(result);
    }
}
