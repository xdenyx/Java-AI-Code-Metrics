package com.research.tasktracker.dto;

import com.research.tasktracker.model.WebhookEventType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class WebhookResponse {

    private Long id;
    private Long projectId;
    private String url;
    private List<WebhookEventType> events = new ArrayList<>();
    private boolean active;
    private String secret;
    private String createdBy;
    private LocalDateTime createdAt;

    public WebhookResponse() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public List<WebhookEventType> getEvents() {
        return events;
    }

    public void setEvents(List<WebhookEventType> events) {
        this.events = events;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
