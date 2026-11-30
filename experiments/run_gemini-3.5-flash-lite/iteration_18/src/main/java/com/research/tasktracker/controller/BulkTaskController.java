package com.research.tasktracker.controller;

import com.research.tasktracker.dto.BulkAssignRequest;
import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkOperationResponseDto;
import com.research.tasktracker.dto.BulkStatusUpdateRequest;
import com.research.tasktracker.service.TaskBulkService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tasks/bulk")
public class BulkTaskController {

    private final TaskBulkService taskBulkService;

    public BulkTaskController(TaskBulkService taskBulkService) {
        this.taskBulkService = taskBulkService;
    }

    @PatchMapping("/status")
    public ResponseEntity<?> bulkStatusUpdate(@Valid @RequestBody BulkStatusUpdateRequest request) {
        try {
            BulkOperationResponseDto response = taskBulkService.bulkStatusUpdate(
                    request.getTaskIds(),
                    request.getTargetStatus(),
                    request.getResolutionComment(),
                    request.isBestEffort()
            );
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(400).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }

    @PatchMapping("/assign")
    public ResponseEntity<?> bulkAssign(@Valid @RequestBody BulkAssignRequest request) {
        try {
            BulkOperationResponseDto response = taskBulkService.bulkAssign(
                    request.getTaskIds(),
                    request.getAssigneeEmail(),
                    request.isBestEffort()
            );
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(400).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }

    @PostMapping("/labels/add")
    public ResponseEntity<?> bulkAddLabel(@Valid @RequestBody BulkLabelRequest request) {
        try {
            BulkOperationResponseDto response = taskBulkService.bulkAddLabel(
                    request.getTaskIds(),
                    request.getLabelId(),
                    request.isBestEffort()
            );
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(400).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }

    @DeleteMapping("/labels/remove")
    public ResponseEntity<?> bulkRemoveLabel(@Valid @RequestBody BulkLabelRequest request) {
        try {
            BulkOperationResponseDto response = taskBulkService.bulkRemoveLabel(
                    request.getTaskIds(),
                    request.getLabelId(),
                    request.isBestEffort()
            );
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(400).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }
}
