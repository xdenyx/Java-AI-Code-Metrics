package com.research.tasktracker.event;

import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.context.ApplicationEvent;

public class TaskOverdueEvent extends ApplicationEvent {

    private final Long taskId;
    private final Long projectId;
    private final String taskTitle;
    private final LocalDate dueDate;
    private final String assigneeEmail;
    private final TaskPriority priority;
    private final TaskStatus status;
    private final LocalDateTime occurredAt;

    public TaskOverdueEvent(
            Object source,
            Long taskId,
            Long projectId,
            String taskTitle,
            LocalDate dueDate,
            String assigneeEmail,
            TaskPriority priority,
            TaskStatus status,
            LocalDateTime occurredAt) {
        super(source);
        this.taskId = taskId;
        this.projectId = projectId;
        this.taskTitle = taskTitle;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
        this.priority = priority;
        this.status = status;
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

    public LocalDate getDueDate() {
        return dueDate;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }
}
