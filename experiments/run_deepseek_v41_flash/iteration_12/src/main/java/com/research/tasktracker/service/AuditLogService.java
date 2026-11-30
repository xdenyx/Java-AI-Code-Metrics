package com.research.tasktracker.service;

import com.research.tasktracker.dto.AuditLogResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.mapper.DtoMapper;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.repository.AuditLogRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class AuditLogService {

    public static final String PRINCIPAL_SYSTEM = "system";

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public AuditLogResponse record(String entityType, Long entityId, AuditAction action, String details) {
        AuditLog auditLog = new AuditLog();
        auditLog.setEntityType(entityType);
        auditLog.setEntityId(entityId);
        auditLog.setAction(action);
        auditLog.setPrincipal(currentPrincipal());
        auditLog.setDetails(details);
        auditLog.setTimestamp(LocalDateTime.now());
        AuditLog saved = auditLogRepository.save(auditLog);
        return DtoMapper.toAuditLogResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> find(String entityType, Long entityId, String principal) {
        boolean hasEntityType = entityType != null && !entityType.trim().isEmpty();
        boolean hasPrincipal = principal != null && !principal.trim().isEmpty();

        List<AuditLog> logs;
        if (hasEntityType && entityId != null) {
            logs = auditLogRepository.findByEntityTypeAndEntityIdOrderByTimestampDesc(entityType.trim(), entityId);
        } else if (hasEntityType) {
            logs = auditLogRepository.findByEntityTypeOrderByTimestampDesc(entityType.trim());
        } else if (entityId != null) {
            logs = auditLogRepository.findByEntityIdOrderByTimestampDesc(entityId);
        } else if (hasPrincipal) {
            logs = auditLogRepository.findByPrincipalOrderByTimestampDesc(principal.trim());
        } else {
            logs = auditLogRepository.findAllByOrderByTimestampDesc();
        }
        return DtoMapper.toAuditLogResponses(logs);
    }

    @Transactional(readOnly = true)
    public AuditLogResponse findById(Long id) {
        AuditLog auditLog = auditLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Audit log not found with id: " + id));
        return DtoMapper.toAuditLogResponse(auditLog);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> findByEntity(String entityType, Long entityId) {
        return DtoMapper.toAuditLogResponses(
                auditLogRepository.findByEntityTypeAndEntityIdOrderByTimestampDesc(entityType, entityId));
    }

    public String currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return PRINCIPAL_SYSTEM;
        }
        String name = authentication.getName();
        if (name == null || name.trim().isEmpty() || "anonymousUser".equals(name)) {
            return PRINCIPAL_SYSTEM;
        }
        return name;
    }
}
