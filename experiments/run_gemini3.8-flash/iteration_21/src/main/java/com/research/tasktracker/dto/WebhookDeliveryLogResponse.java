package com.research.tasktracker.dto;

import com.research.tasktracker.model.DeliveryStatus;
import java.time.LocalDateTime;

public class WebhookDeliveryLogResponse {

    private Long id;
    private Long subscriptionId;
    private Long projectId;
    private String eventId;
    private String eventType;
    private String payload;
    private String signature;
    private DeliveryStatus status;
    private Integer statusCode;
    private String responseBody;
    private int attemptCount;
    private int maxAttempts;
    private LocalDateTime nextRetryAt;
    private LocalDateTime lastAttemptAt;
    private String errorMessage;
    private LocalDateTime createdAt;

    public WebhookDeliveryLogResponse() {
    }

    public WebhookDeliveryLogResponse(Long id, Long subscriptionId, Long projectId, String eventId, String eventType, String payload, String signature, DeliveryStatus status, Integer statusCode, String responseBody, int attemptCount, int maxAttempts, LocalDateTime nextRetryAt, LocalDateTime lastAttemptAt, String errorMessage, LocalDateTime createdAt) {
        this.id = id;
        this.subscriptionId = subscriptionId;
        this.projectId = projectId;
        this.eventId = eventId;
        this.eventType = eventType;
        this.payload = payload;
        this.signature = signature;
        this.status = status;
        this.statusCode = statusCode;
        this.responseBody = responseBody;
        this.attemptCount = attemptCount;
        this.maxAttempts = maxAttempts;
        this.nextRetryAt = nextRetryAt;
        this.lastAttemptAt = lastAttemptAt;
        this.errorMessage = errorMessage;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSubscriptionId() {
        return subscriptionId;
    }

    public void setSubscriptionId(Long subscriptionId) {
        this.subscriptionId = subscriptionId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public void setStatus(DeliveryStatus status) {
        this.status = status;
    }

    public Integer getStatusCode() {
        return statusCode;
    }

    public void setStatusCode(Integer statusCode) {
        this.statusCode = statusCode;
    }

    public String getResponseBody() {
        return responseBody;
    }

    public void setResponseBody(String responseBody) {
        this.responseBody = responseBody;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public void setAttemptCount(int attemptCount) {
        this.attemptCount = attemptCount;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    public LocalDateTime getNextRetryAt() {
        return nextRetryAt;
    }

    public void setNextRetryAt(LocalDateTime nextRetryAt) {
        this.nextRetryAt = nextRetryAt;
    }

    public LocalDateTime getLastAttemptAt() {
        return lastAttemptAt;
    }

    public void setLastAttemptAt(LocalDateTime lastAttemptAt) {
        this.lastAttemptAt = lastAttemptAt;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
