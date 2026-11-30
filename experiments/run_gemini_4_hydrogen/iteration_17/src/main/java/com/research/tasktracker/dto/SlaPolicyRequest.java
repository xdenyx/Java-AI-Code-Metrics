package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class SlaPolicyRequest {

    @NotNull(message = "Priority is required")
    private TaskPriority priority;

    @NotNull(message = "Start within hours is required")
    @Positive(message = "Start within hours must be greater than 0")
    private Integer startWithinHours;

    @NotNull(message = "Resolve within hours is required")
    @Positive(message = "Resolve within hours must be greater than 0")
    private Integer resolveWithinHours;

    private Boolean autoEscalatePriority;

    private Boolean reassignToOwner;

    public SlaPolicyRequest() {
    }

    public SlaPolicyRequest(TaskPriority priority, Integer startWithinHours, Integer resolveWithinHours) {
        this(priority, startWithinHours, resolveWithinHours, Boolean.TRUE, Boolean.TRUE);
    }

    public SlaPolicyRequest(
            TaskPriority priority,
            Integer startWithinHours,
            Integer resolveWithinHours,
            Boolean autoEscalatePriority,
            Boolean reassignToOwner) {
        this.priority = priority;
        this.startWithinHours = startWithinHours;
        this.resolveWithinHours = resolveWithinHours;
        this.autoEscalatePriority = autoEscalatePriority;
        this.reassignToOwner = reassignToOwner;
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

    public Boolean getAutoEscalatePriority() {
        return autoEscalatePriority;
    }

    public void setAutoEscalatePriority(Boolean autoEscalatePriority) {
        this.autoEscalatePriority = autoEscalatePriority;
    }

    public Boolean getReassignToOwner() {
        return reassignToOwner;
    }

    public void setReassignToOwner(Boolean reassignToOwner) {
        this.reassignToOwner = reassignToOwner;
    }
}
