package com.research.tasktracker.event;

import java.time.LocalDateTime;

public class TaskAssignedEvent {

    private final Long taskId;
    private final String taskTitle;
    private final Long projectId;
    private final String assigneeEmail;
    private final String assignedBy;
    private final LocalDateTime timestamp;

    public TaskAssignedEvent(Long taskId, String taskTitle, Long projectId, String assigneeEmail, String assignedBy, LocalDateTime timestamp) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.projectId = projectId;
        this.assigneeEmail = assigneeEmail;
        this.assignedBy = assignedBy;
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

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public String getAssignedBy() {
        return assignedBy;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
