package com.research.tasktracker.model;

public enum WebhookEventType {
    TASK_CREATED,
    TASK_UPDATED,
    TASK_STATUS_CHANGED,
    TASK_ASSIGNED,
    TASK_DELETED,
    PROJECT_UPDATED,
    PROJECT_ARCHIVED,
    PROJECT_UNARCHIVED
}