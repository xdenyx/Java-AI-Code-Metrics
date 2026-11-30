package com.research.tasktracker.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class WebhookSubscriptionResponse {

    private Long id;
    private Long projectId;
    private String projectName;
    private String url;
    private String secret;
    private List<String> events = new ArrayList<String>();
    private boolean active;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private int deliveryCount;

    public WebhookSubscriptionResponse() {
    }

    public WebhookSubscriptionResponse(Long id, Long projectId, String projectName, String url, String secret, List<String> events, boolean active, String description, LocalDateTime createdAt, LocalDateTime updatedAt, int deliveryCount) {
        this.id = id;
        this.projectId = projectId;
        this.projectName = projectName;
        this.url = url;
        this.secret = secret;
        if (events != null) {
            this.events = events;
        }
        this.active = active;
        this.description = description;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.deliveryCount = deliveryCount;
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

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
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

    public List<String> getEvents() {
        return events;
    }

    public void setEvents(List<String> events) {
        this.events = events != null ? events : new ArrayList<String>();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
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

    public int getDeliveryCount() {
        return deliveryCount;
    }

    public void setDeliveryCount(int deliveryCount) {
        this.deliveryCount = deliveryCount;
    }
}
