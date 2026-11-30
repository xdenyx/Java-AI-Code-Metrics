package com.research.tasktracker.controller;

import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkOperationResponse;
import com.research.tasktracker.dto.BulkReassignRequest;
import com.research.tasktracker.dto.BulkStatusUpdateRequest;
import com.research.tasktracker.service.BulkOperationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks/bulk")
public class BulkOperationController {

    private final BulkOperationService bulkOperationService;

    public BulkOperationController(BulkOperationService bulkOperationService) {
        this.bulkOperationService = bulkOperationService;
    }

    @PostMapping("/status")
    public BulkOperationResponse bulkStatus(@Valid @RequestBody BulkStatusUpdateRequest request) {
        return bulkOperationService.bulkStatusUpdate(request);
    }

    @PostMapping("/assignee")
    public BulkOperationResponse bulkReassign(@Valid @RequestBody BulkReassignRequest request) {
        return bulkOperationService.bulkReassign(request);
    }

    @PostMapping("/labels")
    public BulkOperationResponse bulkApplyLabel(@Valid @RequestBody BulkLabelRequest request) {
        return bulkOperationService.bulkApplyLabel(request);
    }
}
