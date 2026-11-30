package com.research.tasktracker.event;

import java.time.LocalDate;

public class TaskOverdueEvent {

    private final Long taskId;
    private final Long projectId;
    private final String taskTitle;
    private final String assigneeEmail;
    private final LocalDate dueDate;

    public TaskOverdueEvent(Long taskId, Long projectId, String taskTitle, String assigneeEmail,
                            LocalDate dueDate) {
        this.taskId = taskId;
        this.projectId = projectId;
        this.taskTitle = taskTitle;
        this.assigneeEmail = assigneeEmail;
        this.dueDate = dueDate;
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
}
