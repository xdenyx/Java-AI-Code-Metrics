package com.research.tasktracker.event;

import java.time.LocalDateTime;

public class TaskCreatedEvent {

    private final Long taskId;
    private final String taskTitle;
    private final Long projectId;
    private final String status;
    private final String priority;
    private final String assigneeEmail;
    private final LocalDateTime timestamp;

    public TaskCreatedEvent(Long taskId, String taskTitle, Long projectId, String status, String priority, String assigneeEmail, LocalDateTime timestamp) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.projectId = projectId;
        this.status = status;
        this.priority = priority;
        this.assigneeEmail = assigneeEmail;
        this.timestamp = timestamp;
    }

    public Long getTaskId() {
        return taskId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getStatus() {
        return status;
    }

    public String getPriority() {
        return priority;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
