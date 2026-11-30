package com.research.tasktracker.event;

import java.time.LocalDateTime;

public class TaskUpdatedEvent {

    private final Long taskId;
    private final String taskTitle;
    private final Long projectId;
    private final String status;
    private final LocalDateTime timestamp;

    public TaskUpdatedEvent(Long taskId, String taskTitle, Long projectId, String status, LocalDateTime timestamp) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.projectId = projectId;
        this.status = status;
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

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
