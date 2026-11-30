package com.research.tasktracker.service;

import com.research.tasktracker.dto.AuditLogResponse;
import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.AuditLogSpecification;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuditLogService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = new HashSet<>(Arrays.asList(
            "id", "entityType", "entityId", "action", "principal", "timestamp"
    ));

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public AuditLogResponse record(String entityType, Long entityId, AuditAction action, String details) {
        return record(entityType, entityId, action, null, null, details);
    }

    public AuditLogResponse record(
            String entityType,
            Long entityId,
            AuditAction action,
            String fallbackPrincipal,
            String fallbackRoles,
            String details) {
        String principal;
        String principalRoles;

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (isRealAuthenticatedUser(authentication)) {
            principal = authentication.getName();
            principalRoles = authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .sorted()
                    .collect(Collectors.joining(","));
            if (principalRoles.isEmpty() && fallbackRoles != null) {
                principalRoles = fallbackRoles;
            }
        } else {
            principal = (fallbackPrincipal != null && !fallbackPrincipal.trim().isEmpty())
                    ? fallbackPrincipal.trim()
                    : "SYSTEM";
            principalRoles = (fallbackRoles != null && !fallbackRoles.trim().isEmpty())
                    ? fallbackRoles.trim()
                    : "SYSTEM";
        }

        AuditLog log = new AuditLog(entityType, entityId, action, principal, principalRoles, details);
        AuditLog saved = auditLogRepository.save(log);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<AuditLogResponse> searchAuditLogs(
            String entityType,
            Long entityId,
            AuditAction action,
            String principal,
            LocalDateTime from,
            LocalDateTime to,
            Pageable pageable) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from must not be after to");
        }

        Pageable effectivePageable = pageable != null
                ? pageable
                : PageRequest.of(0, 20, Sort.by("timestamp").descending());

        if (effectivePageable.isPaged() && effectivePageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must not exceed " + MAX_PAGE_SIZE);
        }

        for (Sort.Order order : effectivePageable.getSort()) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new IllegalArgumentException("Invalid sort field: " + order.getProperty());
            }
        }

        Specification<AuditLog> spec = Specification.where(AuditLogSpecification.hasEntityType(entityType))
                .and(AuditLogSpecification.hasEntityId(entityId))
                .and(AuditLogSpecification.hasAction(action))
                .and(AuditLogSpecification.hasPrincipal(principal))
                .and(AuditLogSpecification.timestampFrom(from))
                .and(AuditLogSpecification.timestampTo(to));

        Page<AuditLog> page = auditLogRepository.findAll(spec, effectivePageable);
        List<AuditLogResponse> content = new ArrayList<>();
        for (AuditLog auditLog : page.getContent()) {
            content.add(mapToResponse(auditLog));
        }

        return new PagedResponse<>(
                content,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }

    @Transactional(readOnly = true)
    public AuditLogResponse getAuditLogById(Long id) {
        AuditLog auditLog = auditLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AuditLog not found with id: " + id));
        return mapToResponse(auditLog);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAuditLogsForEntity(String entityType, Long entityId) {
        if (entityType == null || entityType.trim().isEmpty()) {
            throw new IllegalArgumentException("entityType is required");
        }
        if (entityId == null) {
            throw new IllegalArgumentException("entityId is required");
        }
        List<AuditLog> logs = auditLogRepository
                .findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc(entityType.trim(), entityId);
        List<AuditLogResponse> responses = new ArrayList<>();
        for (AuditLog log : logs) {
            responses.add(mapToResponse(log));
        }
        return responses;
    }

    private boolean isRealAuthenticatedUser(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)
                && authentication.getName() != null
                && !"anonymousUser".equals(authentication.getName());
    }

    private AuditLogResponse mapToResponse(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getEntityType(),
                log.getEntityId(),
                log.getAction(),
                log.getPrincipal(),
                log.getPrincipalRoles(),
                log.getDetails(),
                log.getTimestamp()
        );
    }
}
