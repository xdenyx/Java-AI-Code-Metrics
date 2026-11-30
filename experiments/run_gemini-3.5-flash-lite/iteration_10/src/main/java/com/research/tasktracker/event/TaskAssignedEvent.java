package com.research.tasktracker.event;

import com.research.tasktracker.model.Task;

public class TaskAssignedEvent {

    private final Task task;
    private final String assigneeEmail;

    public TaskAssignedEvent(Task task, String assigneeEmail) {
        this.task = task;
        this.assigneeEmail = assigneeEmail;
    }

    public Task getTask() {
        return task;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }
}
