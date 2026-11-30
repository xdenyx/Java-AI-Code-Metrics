package com.research.tasktracker.event;

public class TaskAssignedEvent {

    private final Long taskId;
    private final Long projectId;
    private final String taskTitle;
    private final String assigneeEmail;

    public TaskAssignedEvent(Long taskId, Long projectId, String taskTitle, String assigneeEmail) {
        this.taskId = taskId;
        this.projectId = projectId;
        this.taskTitle = taskTitle;
        this.assigneeEmail = assigneeEmail;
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
}
