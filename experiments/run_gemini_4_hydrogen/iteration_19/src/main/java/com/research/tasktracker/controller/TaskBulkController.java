package com.research.tasktracker.controller;

import com.research.tasktracker.dto.BulkOperationResponse;
import com.research.tasktracker.dto.BulkTaskAssignRequest;
import com.research.tasktracker.dto.BulkTaskItemResult;
import com.research.tasktracker.dto.BulkTaskLabelRequest;
import com.research.tasktracker.dto.BulkTaskStatusUpdateRequest;
import com.research.tasktracker.model.BulkItemStatus;
import com.research.tasktracker.service.BulkTaskService;
import jakarta.validation.Valid;
import java.util.HashSet;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks/bulk")
@PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
public class TaskBulkController {

    private final BulkTaskService bulkTaskService;

    public TaskBulkController(BulkTaskService bulkTaskService) {
        this.bulkTaskService = bulkTaskService;
    }

    @RequestMapping(value = "/status", method = {RequestMethod.POST, RequestMethod.PATCH})
    public ResponseEntity<BulkOperationResponse> bulkUpdateStatus(
            @Valid @RequestBody BulkTaskStatusUpdateRequest request) {
        BulkOperationResponse response = bulkTaskService.bulkUpdateStatus(request);
        return buildHttpResponse(response);
    }

    @RequestMapping(value = "/assign", method = {RequestMethod.POST, RequestMethod.PATCH})
    public ResponseEntity<BulkOperationResponse> bulkAssignTasks(
            @Valid @RequestBody BulkTaskAssignRequest request) {
        BulkOperationResponse response = bulkTaskService.bulkAssignTasks(request);
        return buildHttpResponse(response);
    }

    @RequestMapping(value = "/labels", method = {RequestMethod.POST, RequestMethod.PATCH})
    public ResponseEntity<BulkOperationResponse> bulkApplyLabels(
            @Valid @RequestBody BulkTaskLabelRequest request) {
        BulkOperationResponse response = bulkTaskService.bulkApplyLabels(request);
        return buildHttpResponse(response);
    }

    private ResponseEntity<BulkOperationResponse> buildHttpResponse(BulkOperationResponse response) {
        if (response.isRolledBack()) {
            return ResponseEntity.status(determineRollbackHttpStatus(response)).body(response);
        }
        return ResponseEntity.ok(response);
    }

    private HttpStatus determineRollbackHttpStatus(BulkOperationResponse response) {
        Set<Integer> failedStatuses = new HashSet<>();
        if (response.getResults() != null) {
            for (BulkTaskItemResult item : response.getResults()) {
                if (item.getItemStatus() == BulkItemStatus.FAILED && item.getHttpStatus() != null) {
                    failedStatuses.add(item.getHttpStatus());
                }
            }
        }
        if (failedStatuses.size() == 1) {
            int code = failedStatuses.iterator().next();
            HttpStatus resolved = HttpStatus.resolve(code);
            if (resolved != null) {
                return resolved;
            }
        }
        return HttpStatus.BAD_REQUEST;
    }
}
