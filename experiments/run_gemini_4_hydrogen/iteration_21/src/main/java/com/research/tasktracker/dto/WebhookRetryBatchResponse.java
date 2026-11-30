package com.research.tasktracker.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class WebhookRetryBatchResponse {

    private LocalDateTime referenceTime;
    private int dueCount;
    private int deliveredCount;
    private int rescheduledCount;
    private int deadLetterCount;
    private List<WebhookDeliveryLogResponse> deliveries = new ArrayList<>();

    public WebhookRetryBatchResponse() {
    }

    public WebhookRetryBatchResponse(
            LocalDateTime referenceTime,
            int dueCount,
            int deliveredCount,
            int rescheduledCount,
            int deadLetterCount,
            List<WebhookDeliveryLogResponse> deliveries) {
        this.referenceTime = referenceTime;
        this.dueCount = dueCount;
        this.deliveredCount = deliveredCount;
        this.rescheduledCount = rescheduledCount;
        this.deadLetterCount = deadLetterCount;
        this.deliveries = deliveries != null ? new ArrayList<>(deliveries) : new ArrayList<>();
    }

    public LocalDateTime getReferenceTime() {
        return referenceTime;
    }

    public void setReferenceTime(LocalDateTime referenceTime) {
        this.referenceTime = referenceTime;
    }

    public int getDueCount() {
        return dueCount;
    }

    public void setDueCount(int dueCount) {
        this.dueCount = dueCount;
    }

    public int getDeliveredCount() {
        return deliveredCount;
    }

    public void setDeliveredCount(int deliveredCount) {
        this.deliveredCount = deliveredCount;
    }

    public int getRescheduledCount() {
        return rescheduledCount;
    }

    public void setRescheduledCount(int rescheduledCount) {
        this.rescheduledCount = rescheduledCount;
    }

    public int getDeadLetterCount() {
        return deadLetterCount;
    }

    public void setDeadLetterCount(int deadLetterCount) {
        this.deadLetterCount = deadLetterCount;
    }

    public List<WebhookDeliveryLogResponse> getDeliveries() {
        return deliveries;
    }

    public void setDeliveries(List<WebhookDeliveryLogResponse> deliveries) {
        this.deliveries = deliveries != null ? new ArrayList<>(deliveries) : new ArrayList<>();
    }
}