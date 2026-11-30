package com.research.tasktracker.dto;

import com.research.tasktracker.model.WebhookEventType;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

public class WebhookSubscriptionResponse {

    private Long id;
    private Long projectId;
    private String url;
    private String secret;
    private String description;
    private Set<WebhookEventType> events = new LinkedHashSet<>();
    private boolean active;
    private int maxRetries;
    private long initialBackoffSeconds;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public WebhookSubscriptionResponse() {
    }

    public WebhookSubscriptionResponse(
            Long id,
            Long projectId,
            String url,
            String secret,
            String description,
            Set<WebhookEventType> events,
            boolean active,
            int maxRetries,
            long initialBackoffSeconds,
            String createdBy,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this.id = id;
        this.projectId = projectId;
        this.url = url;
        this.secret = secret;
        this.description = description;
        this.events = events != null ? new LinkedHashSet<>(events) : new LinkedHashSet<>();
        this.active = active;
        this.maxRetries = maxRetries;
        this.initialBackoffSeconds = initialBackoffSeconds;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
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

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Set<WebhookEventType> getEvents() {
        return events;
    }

    public void setEvents(Set<WebhookEventType> events) {
        this.events = events != null ? new LinkedHashSet<>(events) : new LinkedHashSet<>();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public long getInitialBackoffSeconds() {
        return initialBackoffSeconds;
    }

    public void setInitialBackoffSeconds(long initialBackoffSeconds) {
        this.initialBackoffSeconds = initialBackoffSeconds;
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

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}