package com.research.tasktracker.event;

import com.research.tasktracker.model.Task;

public class TaskOverdueEvent {

    private final Task task;

    public TaskOverdueEvent(Task task) {
        this.task = task;
    }

    public Task getTask() {
        return task;
    }
}
