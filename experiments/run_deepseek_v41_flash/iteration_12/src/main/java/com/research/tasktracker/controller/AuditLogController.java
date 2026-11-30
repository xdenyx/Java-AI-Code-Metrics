package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AuditLogResponse;
import com.research.tasktracker.service.AuditLogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping
    public List<AuditLogResponse> getAuditLogs(@RequestParam(required = false) String entityType,
                                               @RequestParam(required = false) Long entityId,
                                               @RequestParam(required = false) String principal) {
        return auditLogService.find(entityType, entityId, principal);
    }

    @GetMapping("/{id}")
    public AuditLogResponse getAuditLogById(@PathVariable Long id) {
        return auditLogService.findById(id);
    }
}
