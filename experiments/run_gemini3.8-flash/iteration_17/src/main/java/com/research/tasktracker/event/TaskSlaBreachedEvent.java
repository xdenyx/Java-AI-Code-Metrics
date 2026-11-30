package com.research.tasktracker.event;

import com.research.tasktracker.model.TaskPriority;
import java.time.LocalDateTime;

public class TaskSlaBreachedEvent {

    private final Long taskId;
    private final String taskTitle;
    private final Long projectId;
    private final TaskPriority previousPriority;
    private final TaskPriority newPriority;
    private final String ownerEmail;
    private final LocalDateTime timestamp;

    public TaskSlaBreachedEvent(Long taskId, String taskTitle, Long projectId, TaskPriority previousPriority, TaskPriority newPriority, String ownerEmail, LocalDateTime timestamp) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.projectId = projectId;
        this.previousPriority = previousPriority;
        this.newPriority = newPriority;
        this.ownerEmail = ownerEmail;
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

    public TaskPriority getPreviousPriority() {
        return previousPriority;
    }

    public TaskPriority getNewPriority() {
        return newPriority;
    }

    public String getOwnerEmail() {
        return ownerEmail;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
