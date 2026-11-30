package com.research.tasktracker.event;

import java.time.LocalDateTime;

public class TaskDeletedEvent {

    private final Long taskId;
    private final String taskTitle;
    private final Long projectId;
    private final LocalDateTime timestamp;

    public TaskDeletedEvent(Long taskId, String taskTitle, Long projectId, LocalDateTime timestamp) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.projectId = projectId;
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

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
