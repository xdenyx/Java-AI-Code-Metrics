package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ImportStrategy;
import com.research.tasktracker.dto.ProjectExportResponse;
import com.research.tasktracker.dto.ProjectImportRequest;
import com.research.tasktracker.dto.ProjectImportResponse;
import com.research.tasktracker.service.ProjectExportImportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProjectExportImportController {

    private final ProjectExportImportService exportImportService;
    private final ObjectMapper objectMapper;

    public ProjectExportImportController(ProjectExportImportService exportImportService,
                                         ObjectMapper objectMapper) {
        this.exportImportService = exportImportService;
        this.objectMapper = objectMapper;
    }

    @GetMapping({"/api/projects/{projectId}/export", "/api/projects/{projectId}/snapshot"})
    public ResponseEntity<ProjectExportResponse> exportProject(
            @PathVariable("projectId") Long projectId) {
        ProjectExportResponse export = exportImportService.exportProject(projectId);
        return ResponseEntity.ok(export);
    }

    @PostMapping({"/api/projects/{projectId}/import", "/api/projects/{projectId}/snapshot"})
    public ResponseEntity<ProjectImportResponse> importIntoProject(
            @PathVariable("projectId") Long projectId,
            @RequestParam(value = "strategy", required = false) String queryStrategy,
            @RequestBody JsonNode bodyNode) {
        ProjectImportRequest importRequest = resolveImportRequest(bodyNode, queryStrategy);
        ImportStrategy effectiveStrategy = queryStrategy != null ? ImportStrategy.fromString(queryStrategy) : importRequest.getStrategy();
        ProjectImportResponse response = exportImportService.importProject(projectId, importRequest, effectiveStrategy);
        return ResponseEntity.ok(response);
    }

    @PostMapping({"/api/projects/import", "/api/projects/snapshot"})
    public ResponseEntity<ProjectImportResponse> importProjectNew(
            @RequestParam(value = "strategy", required = false) String queryStrategy,
            @RequestBody JsonNode bodyNode) {
        ProjectImportRequest importRequest = resolveImportRequest(bodyNode, queryStrategy);
        ImportStrategy effectiveStrategy = queryStrategy != null ? ImportStrategy.fromString(queryStrategy) : importRequest.getStrategy();
        ProjectImportResponse response = exportImportService.importProject(null, importRequest, effectiveStrategy);
        return new ResponseEntity<ProjectImportResponse>(response, HttpStatus.CREATED);
    }

    private ProjectImportRequest resolveImportRequest(JsonNode bodyNode, String queryStrategy) {
        if (bodyNode == null || bodyNode.isNull()) {
            throw new IllegalArgumentException("Import request body cannot be null");
        }

        try {
            if (bodyNode.has("snapshot") && !bodyNode.get("snapshot").isNull()) {
                ProjectImportRequest req = objectMapper.treeToValue(bodyNode, ProjectImportRequest.class);
                if (queryStrategy != null) {
                    req.setStrategy(ImportStrategy.fromString(queryStrategy));
                }
                return req;
            } else if (bodyNode.has("project") && !bodyNode.get("project").isNull()) {
                ProjectImportRequest req = objectMapper.treeToValue(bodyNode, ProjectImportRequest.class);
                if (queryStrategy != null) {
                    req.setStrategy(ImportStrategy.fromString(queryStrategy));
                }
                return req;
            } else {
                ProjectExportResponse snapshot = objectMapper.treeToValue(bodyNode, ProjectExportResponse.class);
                ImportStrategy strat = queryStrategy != null ? ImportStrategy.fromString(queryStrategy) : ImportStrategy.SKIP;
                if (bodyNode.has("strategy")) {
                    strat = ImportStrategy.fromString(bodyNode.get("strategy").asText());
                }
                return new ProjectImportRequest(snapshot, strat);
            }
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid project snapshot format: " + ex.getMessage(), ex);
        }
    }
}
