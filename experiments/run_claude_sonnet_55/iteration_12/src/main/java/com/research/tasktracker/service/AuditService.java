package com.research.tasktracker.service;

import com.research.tasktracker.dto.AuditLogResponse;
import com.research.tasktracker.dto.PageResponse;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.repository.AuditLogRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class AuditService {

    public static final int MAX_PAGE_SIZE = 100;

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void record(String entityType, Long entityId, String action, String details) {
        recordAs(currentPrincipal(), entityType, entityId, action, details);
    }

    public void recordAs(String principal, String entityType, Long entityId, String action,
                         String details) {
        AuditLog log = new AuditLog();
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setAction(action);
        log.setPrincipal(principal == null || principal.isEmpty() ? "anonymous" : principal);
        log.setTimestamp(LocalDateTime.now());
        if (details != null && details.length() > 1000) {
            details = details.substring(0, 1000);
        }
        log.setDetails(details);
        auditLogRepository.save(log);
    }

    public String currentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth instanceof AnonymousAuthenticationToken || !auth.isAuthenticated()) {
            return "anonymous";
        }
        return auth.getName();
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(String entityType, Long entityId, String principal,
                                                 String action, int page, int size) {
        if (page < 0) {
            throw new InvalidRequestException("page must be >= 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        final String type = blankToNull(entityType);
        final String who = blankToNull(principal);
        final String act = blankToNull(action);
        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (type != null) {
                predicates.add(cb.equal(root.get("entityType"), type));
            }
            if (entityId != null) {
                predicates.add(cb.equal(root.get("entityId"), entityId));
            }
            if (who != null) {
                predicates.add(cb.equal(root.get("principal"), who));
            }
            if (act != null) {
                predicates.add(cb.equal(root.get("action"), act));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Sort sort = Sort.by(Sort.Direction.DESC, "timestamp").and(Sort.by(Sort.Direction.DESC, "id"));
        Page<AuditLog> result = auditLogRepository.findAll(spec, PageRequest.of(page, size, sort));
        List<AuditLogResponse> content = new ArrayList<>();
        for (AuditLog log : result.getContent()) {
            AuditLogResponse r = new AuditLogResponse();
            r.setId(log.getId());
            r.setEntityType(log.getEntityType());
            r.setEntityId(log.getEntityId());
            r.setAction(log.getAction());
            r.setPrincipal(log.getPrincipal());
            r.setTimestamp(log.getTimestamp());
            r.setDetails(log.getDetails());
            content.add(r);
        }
        return new PageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    private String blankToNull(String s) {
        return (s == null || s.trim().isEmpty()) ? null : s.trim();
    }
}
