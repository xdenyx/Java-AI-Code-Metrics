package com.research.tasktracker.dto;

import com.research.tasktracker.model.WebhookDeliveryLog;
import java.time.LocalDateTime;

public class WebhookDeliveryLogDto {

    private Long id;
    private Long subscriptionId;
    private String eventType;
    private String payload;
    private boolean success;
    private Integer responseStatus;
    private String errorMessage;
    private int attemptCount;
    private LocalDateTime nextRetryTime;
    private LocalDateTime createdAt;

    public WebhookDeliveryLogDto() {
    }

    public WebhookDeliveryLogDto(Long id, Long subscriptionId, String eventType, String payload, boolean success, Integer responseStatus, String errorMessage, int attemptCount, LocalDateTime nextRetryTime, LocalDateTime createdAt) {
        this.id = id;
        this.subscriptionId = subscriptionId;
        this.eventType = eventType;
        this.payload = payload;
        this.success = success;
        this.responseStatus = responseStatus;
        this.errorMessage = errorMessage;
        this.attemptCount = attemptCount;
        this.nextRetryTime = nextRetryTime;
        this.createdAt = createdAt;
    }

    public static WebhookDeliveryLogDto fromEntity(WebhookDeliveryLog log) {
        Long sId = log.getSubscription() != null ? log.getSubscription().getId() : null;
        return new WebhookDeliveryLogDto(
                log.getId(),
                sId,
                log.getEventType(),
                log.getPayload(),
                log.isSuccess(),
                log.getResponseStatus(),
                log.getErrorMessage(),
                log.getAttemptCount(),
                log.getNextRetryTime(),
                log.getCreatedAt()
        );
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

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public Integer getResponseStatus() {
        return responseStatus;
    }

    public void setResponseStatus(Integer responseStatus) {
        this.responseStatus = responseStatus;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public void setAttemptCount(int attemptCount) {
        this.attemptCount = attemptCount;
    }

    public LocalDateTime getNextRetryTime() {
        return nextRetryTime;
    }

    public void setNextRetryTime(LocalDateTime nextRetryTime) {
        this.nextRetryTime = nextRetryTime;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
