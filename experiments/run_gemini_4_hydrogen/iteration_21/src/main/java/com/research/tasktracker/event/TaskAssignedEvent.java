package com.research.tasktracker.event;

import com.research.tasktracker.model.TaskPriority;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.context.ApplicationEvent;

public class TaskAssignedEvent extends ApplicationEvent {

    private final Long taskId;
    private final Long projectId;
    private final String taskTitle;
    private final String assigneeEmail;
    private final LocalDate dueDate;
    private final TaskPriority priority;
    private final LocalDateTime occurredAt;

    public TaskAssignedEvent(
            Object source,
            Long taskId,
            Long projectId,
            String taskTitle,
            String assigneeEmail,
            LocalDate dueDate,
            TaskPriority priority,
            LocalDateTime occurredAt) {
        super(source);
        this.taskId = taskId;
        this.projectId = projectId;
        this.taskTitle = taskTitle;
        this.assigneeEmail = assigneeEmail;
        this.dueDate = dueDate;
        this.priority = priority;
        this.occurredAt = occurredAt != null ? occurredAt : LocalDateTime.now();
    }

    public Long getTaskId() {
        return taskId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }
}
