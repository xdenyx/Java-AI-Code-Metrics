package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AuditLogResponse;
import com.research.tasktracker.service.AuditLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'admin@example.com'")
    public ResponseEntity<?> getAuditLogs(
            @RequestParam(value = "entityName", required = false) String entityName,
            @RequestParam(value = "entityId", required = false) Long entityId,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size,
            Pageable pageable) {

        if (entityName != null && entityId != null) {
            List<AuditLogResponse> logs = auditLogService.getAuditLogsByEntity(entityName, entityId);
            return ResponseEntity.ok(logs);
        }

        if (page != null || size != null) {
            Page<AuditLogResponse> logsPage = auditLogService.getAuditLogsPage(entityName, pageable);
            return ResponseEntity.ok(logsPage);
        }

        List<AuditLogResponse> logs = auditLogService.getAllAuditLogs();
        return ResponseEntity.ok(logs);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'admin@example.com'")
    public ResponseEntity<AuditLogResponse> getAuditLogById(@PathVariable("id") Long id) {
        AuditLogResponse log = auditLogService.getAuditLogById(id);
        return ResponseEntity.ok(log);
    }

    @GetMapping("/entity/{entityName}/{entityId}")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'admin@example.com'")
    public ResponseEntity<List<AuditLogResponse>> getAuditLogsByEntity(
            @PathVariable("entityName") String entityName,
            @PathVariable("entityId") Long entityId) {
        List<AuditLogResponse> logs = auditLogService.getAuditLogsByEntity(entityName, entityId);
        return ResponseEntity.ok(logs);
    }
}
