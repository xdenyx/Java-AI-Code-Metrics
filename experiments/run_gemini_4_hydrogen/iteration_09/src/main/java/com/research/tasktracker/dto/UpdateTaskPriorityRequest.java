package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import jakarta.validation.constraints.NotNull;

public class UpdateTaskPriorityRequest {

    @NotNull(message = "Priority is required")
    private TaskPriority priority;

    public UpdateTaskPriorityRequest() {
    }

    public UpdateTaskPriorityRequest(TaskPriority priority) {
        this.priority = priority;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }
}
