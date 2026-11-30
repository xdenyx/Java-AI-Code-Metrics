package com.research.tasktracker.model.event;

public class TaskAssignedEvent {

    private final Long taskId;
    private final String taskTitle;
    private final String assigneeEmail;

    public TaskAssignedEvent(Long taskId, String taskTitle, String assigneeEmail) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.assigneeEmail = assigneeEmail;
    }

    public Long getTaskId() {
        return taskId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }
}
