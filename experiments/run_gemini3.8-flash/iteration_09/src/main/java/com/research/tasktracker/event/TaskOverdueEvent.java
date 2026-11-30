package com.research.tasktracker.event;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class TaskOverdueEvent {

    private final Long taskId;
    private final String taskTitle;
    private final Long projectId;
    private final String assigneeEmail;
    private final LocalDate dueDate;
    private final LocalDateTime timestamp;

    public TaskOverdueEvent(Long taskId, String taskTitle, Long projectId, String assigneeEmail, LocalDate dueDate, LocalDateTime timestamp) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.projectId = projectId;
        this.assigneeEmail = assigneeEmail;
        this.dueDate = dueDate;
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

    public LocalDate getDueDate() {
        return dueDate;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
