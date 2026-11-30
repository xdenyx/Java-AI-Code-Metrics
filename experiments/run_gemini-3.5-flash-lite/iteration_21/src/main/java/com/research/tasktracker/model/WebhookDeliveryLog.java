package com.research.tasktracker.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "webhook_delivery_logs")
public class WebhookDeliveryLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subscription_id", nullable = false)
    private WebhookSubscription subscription;

    @Column(nullable = false)
    private String eventType;

    @Column(nullable = false, length = 4000)
    private String payload;

    @Column(nullable = false)
    private boolean success;

    private Integer responseStatus;

    @Column(length = 2000)
    private String errorMessage;

    @Column(nullable = false)
    private int attemptCount;

    @Column(nullable = false)
    private LocalDateTime nextRetryTime;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public WebhookDeliveryLog() {
        this.createdAt = LocalDateTime.now();
        this.nextRetryTime = LocalDateTime.now();
    }

    public WebhookDeliveryLog(WebhookSubscription subscription, String eventType, String payload, boolean success, Integer responseStatus, String errorMessage, int attemptCount, LocalDateTime nextRetryTime) {
        this.subscription = subscription;
        this.eventType = eventType;
        this.payload = payload;
        this.success = success;
        this.responseStatus = responseStatus;
        this.errorMessage = errorMessage;
        this.attemptCount = attemptCount;
        this.nextRetryTime = nextRetryTime != null ? nextRetryTime : LocalDateTime.now();
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public WebhookSubscription getSubscription() {
        return subscription;
    }

    public void setSubscription(WebhookSubscription subscription) {
        this.subscription = subscription;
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
