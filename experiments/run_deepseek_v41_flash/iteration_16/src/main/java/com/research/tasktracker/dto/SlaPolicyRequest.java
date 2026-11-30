package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class SlaPolicyRequest {

    @NotNull(message = "Priority is required")
    private TaskPriority priority;

    @NotNull(message = "startWithinHours is required")
    @Min(value = 1, message = "startWithinHours must be at least 1")
    private Integer startWithinHours;

    @NotNull(message = "resolveWithinHours is required")
    @Min(value = 1, message = "resolveWithinHours must be at least 1")
    private Integer resolveWithinHours;

    public SlaPolicyRequest() {
    }

    public SlaPolicyRequest(TaskPriority priority, Integer startWithinHours, Integer resolveWithinHours) {
        this.priority = priority;
        this.startWithinHours = startWithinHours;
        this.resolveWithinHours = resolveWithinHours;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public Integer getStartWithinHours() {
        return startWithinHours;
    }

    public void setStartWithinHours(Integer startWithinHours) {
        this.startWithinHours = startWithinHours;
    }

    public Integer getResolveWithinHours() {
        return resolveWithinHours;
    }

    public void setResolveWithinHours(Integer resolveWithinHours) {
        this.resolveWithinHours = resolveWithinHours;
    }
}
