package com.research.tasktracker.event;

import com.research.tasktracker.model.WebhookEventType;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.ApplicationEvent;

public class WebhookDomainEvent extends ApplicationEvent {

    private final Long projectId;
    private final WebhookEventType eventType;
    private final String entityType;
    private final Long entityId;
    private final Map<String, Object> data;
    private final LocalDateTime occurredAt;

    public WebhookDomainEvent(
            Object source,
            Long projectId,
            WebhookEventType eventType,
            String entityType,
            Long entityId,
            Map<String, Object> data,
            LocalDateTime occurredAt) {
        super(source);
        this.projectId = projectId;
        this.eventType = eventType;
        this.entityType = entityType;
        this.entityId = entityId;
        this.data = data != null ? new LinkedHashMap<>(data) : new LinkedHashMap<>();
        this.occurredAt = occurredAt != null ? occurredAt : LocalDateTime.now();
    }

    public Long getProjectId() {
        return projectId;
    }

    public WebhookEventType getEventType() {
        return eventType;
    }

    public String getEntityType() {
        return entityType;
    }

    public Long getEntityId() {
        return entityId;
    }

    public Map<String, Object> getData() {
        return data;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }
}