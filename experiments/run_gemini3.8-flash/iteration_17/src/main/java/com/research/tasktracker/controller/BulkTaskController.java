package com.research.tasktracker.controller;

import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkOperationMode;
import com.research.tasktracker.dto.BulkOperationResponse;
import com.research.tasktracker.dto.BulkReassignRequest;
import com.research.tasktracker.dto.BulkStatusUpdateRequest;
import com.research.tasktracker.dto.BulkTaskRequest;
import com.research.tasktracker.service.BulkTaskService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BulkTaskController {

    private final BulkTaskService bulkTaskService;

    public BulkTaskController(BulkTaskService bulkTaskService) {
        this.bulkTaskService = bulkTaskService;
    }

    @PostMapping({"/api/tasks/bulk/status", "/api/projects/{projectId}/tasks/bulk/status", "/api/tasks/bulk-status"})
    public ResponseEntity<BulkOperationResponse> bulkUpdateStatusPost(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "mode", required = false) String queryMode,
            @Valid @RequestBody BulkStatusUpdateRequest request) {
        BulkOperationMode overrideMode = queryMode != null ? BulkOperationMode.fromString(queryMode) : null;
        BulkOperationResponse response = bulkTaskService.bulkUpdateStatus(projectId, request, overrideMode);
        return ResponseEntity.ok(response);
    }

    @PutMapping({"/api/tasks/bulk/status", "/api/projects/{projectId}/tasks/bulk/status", "/api/tasks/bulk-status"})
    public ResponseEntity<BulkOperationResponse> bulkUpdateStatusPut(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "mode", required = false) String queryMode,
            @Valid @RequestBody BulkStatusUpdateRequest request) {
        BulkOperationMode overrideMode = queryMode != null ? BulkOperationMode.fromString(queryMode) : null;
        BulkOperationResponse response = bulkTaskService.bulkUpdateStatus(projectId, request, overrideMode);
        return ResponseEntity.ok(response);
    }

    @PostMapping({"/api/tasks/bulk/assign", "/api/projects/{projectId}/tasks/bulk/assign", "/api/tasks/bulk-assign", "/api/tasks/bulk/reassign"})
    public ResponseEntity<BulkOperationResponse> bulkReassignPost(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "mode", required = false) String queryMode,
            @Valid @RequestBody BulkReassignRequest request) {
        BulkOperationMode overrideMode = queryMode != null ? BulkOperationMode.fromString(queryMode) : null;
        BulkOperationResponse response = bulkTaskService.bulkReassign(projectId, request, overrideMode);
        return ResponseEntity.ok(response);
    }

    @PutMapping({"/api/tasks/bulk/assign", "/api/projects/{projectId}/tasks/bulk/assign", "/api/tasks/bulk-assign", "/api/tasks/bulk/reassign"})
    public ResponseEntity<BulkOperationResponse> bulkReassignPut(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "mode", required = false) String queryMode,
            @Valid @RequestBody BulkReassignRequest request) {
        BulkOperationMode overrideMode = queryMode != null ? BulkOperationMode.fromString(queryMode) : null;
        BulkOperationResponse response = bulkTaskService.bulkReassign(projectId, request, overrideMode);
        return ResponseEntity.ok(response);
    }

    @PostMapping({"/api/tasks/bulk/labels", "/api/projects/{projectId}/tasks/bulk/labels", "/api/tasks/bulk-labels", "/api/tasks/bulk/tags"})
    public ResponseEntity<BulkOperationResponse> bulkLabelsPost(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "mode", required = false) String queryMode,
            @Valid @RequestBody BulkLabelRequest request) {
        BulkOperationMode overrideMode = queryMode != null ? BulkOperationMode.fromString(queryMode) : null;
        BulkOperationResponse response = bulkTaskService.bulkLabels(projectId, request, overrideMode);
        return ResponseEntity.ok(response);
    }

    @PutMapping({"/api/tasks/bulk/labels", "/api/projects/{projectId}/tasks/bulk/labels", "/api/tasks/bulk-labels", "/api/tasks/bulk/tags"})
    public ResponseEntity<BulkOperationResponse> bulkLabelsPut(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "mode", required = false) String queryMode,
            @Valid @RequestBody BulkLabelRequest request) {
        BulkOperationMode overrideMode = queryMode != null ? BulkOperationMode.fromString(queryMode) : null;
        BulkOperationResponse response = bulkTaskService.bulkLabels(projectId, request, overrideMode);
        return ResponseEntity.ok(response);
    }

    @PostMapping({"/api/tasks/bulk", "/api/projects/{projectId}/tasks/bulk"})
    public ResponseEntity<BulkOperationResponse> bulkGeneralPost(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "mode", required = false) String queryMode,
            @Valid @RequestBody BulkTaskRequest request) {
        BulkOperationMode overrideMode = queryMode != null ? BulkOperationMode.fromString(queryMode) : null;
        BulkOperationResponse response = bulkTaskService.bulkGeneralOperation(projectId, request, overrideMode);
        return ResponseEntity.ok(response);
    }

    @PutMapping({"/api/tasks/bulk", "/api/projects/{projectId}/tasks/bulk"})
    public ResponseEntity<BulkOperationResponse> bulkGeneralPut(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "mode", required = false) String queryMode,
            @Valid @RequestBody BulkTaskRequest request) {
        BulkOperationMode overrideMode = queryMode != null ? BulkOperationMode.fromString(queryMode) : null;
        BulkOperationResponse response = bulkTaskService.bulkGeneralOperation(projectId, request, overrideMode);
        return ResponseEntity.ok(response);
    }
}
