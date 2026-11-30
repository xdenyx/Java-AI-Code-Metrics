package com.research.tasktracker.event;

import java.time.LocalDateTime;

public class TaskStatusChangedEvent {

    private final Long taskId;
    private final String taskTitle;
    private final Long projectId;
    private final String oldStatus;
    private final String newStatus;
    private final String comment;
    private final LocalDateTime timestamp;

    public TaskStatusChangedEvent(Long taskId, String taskTitle, Long projectId, String oldStatus, String newStatus, String comment, LocalDateTime timestamp) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.projectId = projectId;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.comment = comment;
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

    public String getOldStatus() {
        return oldStatus;
    }

    public String getNewStatus() {
        return newStatus;
    }

    public String getComment() {
        return comment;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
