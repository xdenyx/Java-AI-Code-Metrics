package com.research.tasktracker.model.event;

import java.time.LocalDate;

public class TaskOverdueEvent {

    private final Long taskId;
    private final String taskTitle;
    private final LocalDate dueDate;
    private final String assigneeEmail;

    public TaskOverdueEvent(Long taskId, String taskTitle, LocalDate dueDate, String assigneeEmail) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
    }

    public Long getTaskId() {
        return taskId;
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
}
