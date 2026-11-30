package com.research.tasktracker.dto;

import com.research.tasktracker.model.AuditAction;
import java.time.LocalDateTime;

public class AuditLogResponse {

    private Long id;
    private String entityType;
    private Long entityId;
    private AuditAction action;
    private String principal;
    private String principalRoles;
    private String details;
    private LocalDateTime timestamp;

    public AuditLogResponse() {
    }

    public AuditLogResponse(
            Long id,
            String entityType,
            Long entityId,
            AuditAction action,
            String principal,
            String principalRoles,
            String details,
            LocalDateTime timestamp) {
        this.id = id;
        this.entityType = entityType;
        this.entityId = entityId;
        this.action = action;
        this.principal = principal;
        this.principalRoles = principalRoles;
        this.details = details;
        this.timestamp = timestamp;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String entityType) {
        this.entityType = entityType;
    }

    public Long getEntityId() {
        return entityId;
    }

    public void setEntityId(Long entityId) {
        this.entityId = entityId;
    }

    public AuditAction getAction() {
        return action;
    }

    public void setAction(AuditAction action) {
        this.action = action;
    }

    public String getPrincipal() {
        return principal;
    }

    public void setPrincipal(String principal) {
        this.principal = principal;
    }

    public String getPrincipalRoles() {
        return principalRoles;
    }

    public void setPrincipalRoles(String principalRoles) {
        this.principalRoles = principalRoles;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
}
