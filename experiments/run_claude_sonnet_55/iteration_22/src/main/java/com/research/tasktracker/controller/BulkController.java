package com.research.tasktracker.controller;

import com.research.tasktracker.dto.BulkAssignRequest;
import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkResponse;
import com.research.tasktracker.dto.BulkStatusRequest;
import com.research.tasktracker.service.BulkService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/bulk")
public class BulkController {

    private final BulkService bulkService;

    public BulkController(BulkService bulkService) {
        this.bulkService = bulkService;
    }

    @PostMapping("/status")
    public BulkResponse status(@PathVariable Long projectId, @Valid @RequestBody BulkStatusRequest request) {
        return bulkService.bulkStatus(projectId, request);
    }

    @PostMapping("/assignee")
    public BulkResponse assign(@PathVariable Long projectId, @Valid @RequestBody BulkAssignRequest request) {
        return bulkService.bulkAssign(projectId, request);
    }

    @PostMapping("/labels")
    public BulkResponse labels(@PathVariable Long projectId, @Valid @RequestBody BulkLabelRequest request) {
        return bulkService.bulkLabel(projectId, request);
    }
}
