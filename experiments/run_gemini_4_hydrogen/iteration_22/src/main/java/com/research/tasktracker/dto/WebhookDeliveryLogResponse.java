package com.research.tasktracker.dto;

import com.research.tasktracker.model.WebhookDeliveryStatus;
import com.research.tasktracker.model.WebhookEventType;
import java.time.LocalDateTime;

public class WebhookDeliveryLogResponse {

    private Long id;
    private Long subscriptionId;
    private Long projectId;
    private WebhookEventType eventType;
    private String eventId;
    private String payload;
    private String signature;
    private WebhookDeliveryStatus status;
    private int attemptCount;
    private int maxRetries;
    private Integer httpStatusCode;
    private String responseBody;
    private String errorMessage;
    private LocalDateTime nextRetryAt;
    private LocalDateTime lastAttemptAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime createdAt;

    public WebhookDeliveryLogResponse() {
    }

    public WebhookDeliveryLogResponse(
            Long id,
            Long subscriptionId,
            Long projectId,
            WebhookEventType eventType,
            String eventId,
            String payload,
            String signature,
            WebhookDeliveryStatus status,
            int attemptCount,
            int maxRetries,
            Integer httpStatusCode,
            String responseBody,
            String errorMessage,
            LocalDateTime nextRetryAt,
            LocalDateTime lastAttemptAt,
            LocalDateTime deliveredAt,
            LocalDateTime createdAt) {
        this.id = id;
        this.subscriptionId = subscriptionId;
        this.projectId = projectId;
        this.eventType = eventType;
        this.eventId = eventId;
        this.payload = payload;
        this.signature = signature;
        this.status = status;
        this.attemptCount = attemptCount;
        this.maxRetries = maxRetries;
        this.httpStatusCode = httpStatusCode;
        this.responseBody = responseBody;
        this.errorMessage = errorMessage;
        this.nextRetryAt = nextRetryAt;
        this.lastAttemptAt = lastAttemptAt;
        this.deliveredAt = deliveredAt;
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

    public WebhookEventType getEventType() {
        return eventType;
    }

    public void setEventType(WebhookEventType eventType) {
        this.eventType = eventType;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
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

    public WebhookDeliveryStatus getStatus() {
        return status;
    }

    public void setStatus(WebhookDeliveryStatus status) {
        this.status = status;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public void setAttemptCount(int attemptCount) {
        this.attemptCount = attemptCount;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public Integer getHttpStatusCode() {
        return httpStatusCode;
    }

    public void setHttpStatusCode(Integer httpStatusCode) {
        this.httpStatusCode = httpStatusCode;
    }

    public String getResponseBody() {
        return responseBody;
    }

    public void setResponseBody(String responseBody) {
        this.responseBody = responseBody;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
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

    public LocalDateTime getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(LocalDateTime deliveredAt) {
        this.deliveredAt = deliveredAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}