package com.research.tasktracker.model;

public enum WebhookDeliveryStatus {
    PENDING,
    RETRY_SCHEDULED,
    DELIVERED,
    DEAD_LETTER
}