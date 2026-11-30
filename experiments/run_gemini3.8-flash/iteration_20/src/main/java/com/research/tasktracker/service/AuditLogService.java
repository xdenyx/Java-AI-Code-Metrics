package com.research.tasktracker.service;

import com.research.tasktracker.dto.AuditLogResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.repository.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public AuditLog log(String entityName, Long entityId, String action, String details) {
        String principal = getCurrentPrincipal();
        AuditLog auditLog = new AuditLog(entityName, entityId, action, principal, LocalDateTime.now(), details);
        return auditLogRepository.save(auditLog);
    }

    public AuditLog log(String entityName, Long entityId, String action, String principal, String details) {
        String effectivePrincipal = (principal != null && !principal.trim().isEmpty()) ? principal : getCurrentPrincipal();
        AuditLog auditLog = new AuditLog(entityName, entityId, action, effectivePrincipal, LocalDateTime.now(), details);
        return auditLogRepository.save(auditLog);
    }

    private String getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "SYSTEM";
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAllAuditLogs() {
        List<AuditLog> logs = auditLogRepository.findAll();
        List<AuditLogResponse> responses = new ArrayList<AuditLogResponse>();
        for (AuditLog log : logs) {
            responses.add(mapToResponse(log));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getAuditLogsPage(String entityName, Pageable pageable) {
        Page<AuditLog> page;
        if (entityName != null && !entityName.trim().isEmpty()) {
            page = auditLogRepository.findByEntityName(entityName.trim(), pageable);
        } else {
            page = auditLogRepository.findAll(pageable);
        }
        return page.map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAuditLogsByEntity(String entityName, Long entityId) {
        if (entityName == null || entityName.trim().isEmpty()) {
            throw new IllegalArgumentException("Entity name cannot be empty");
        }
        List<AuditLog> logs = auditLogRepository.findByEntityNameAndEntityIdOrderByTimestampDesc(entityName, entityId);
        List<AuditLogResponse> responses = new ArrayList<AuditLogResponse>();
        for (AuditLog log : logs) {
            responses.add(mapToResponse(log));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public AuditLogResponse getAuditLogById(Long id) {
        AuditLog log = auditLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Audit log not found with id: " + id));
        return mapToResponse(log);
    }

    public AuditLogResponse mapToResponse(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getEntityName(),
                log.getEntityId(),
                log.getAction(),
                log.getPrincipal(),
                log.getTimestamp(),
                log.getDetails()
        );
    }
}
