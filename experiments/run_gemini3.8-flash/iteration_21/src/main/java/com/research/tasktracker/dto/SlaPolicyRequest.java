package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.research.tasktracker.model.TaskPriority;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class SlaPolicyRequest {

    @NotNull(message = "Task priority is required")
    private TaskPriority priority;

    @NotNull(message = "Response time hours is required")
    @Min(value = 1, message = "Response time must be at least 1 hour")
    @JsonAlias({"responseHours", "timeToStartHours", "startDueHours", "responseTime"})
    private Integer responseTimeHours;

    @NotNull(message = "Resolution time hours is required")
    @Min(value = 1, message = "Resolution time must be at least 1 hour")
    @JsonAlias({"resolutionHours", "resolveHours", "timeToResolveHours", "resolveDueHours", "resolutionTime"})
    private Integer resolutionTimeHours;

    public SlaPolicyRequest() {
    }

    public SlaPolicyRequest(TaskPriority priority, Integer responseTimeHours, Integer resolutionTimeHours) {
        this.priority = priority;
        this.responseTimeHours = responseTimeHours;
        this.resolutionTimeHours = resolutionTimeHours;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public Integer getResponseTimeHours() {
        return responseTimeHours;
    }

    public void setResponseTimeHours(Integer responseTimeHours) {
        this.responseTimeHours = responseTimeHours;
    }

    public Integer getResolutionTimeHours() {
        return resolutionTimeHours;
    }

    public void setResolutionTimeHours(Integer resolutionTimeHours) {
        this.resolutionTimeHours = resolutionTimeHours;
    }
}
