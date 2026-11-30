package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;

public class SlaPolicyResponse {

    private Long id;
    private Long projectId;
    private TaskPriority priority;
    private int startWithinMinutes;
    private int resolveWithinMinutes;

    public SlaPolicyResponse() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public int getStartWithinMinutes() {
        return startWithinMinutes;
    }

    public void setStartWithinMinutes(int startWithinMinutes) {
        this.startWithinMinutes = startWithinMinutes;
    }

    public int getResolveWithinMinutes() {
        return resolveWithinMinutes;
    }

    public void setResolveWithinMinutes(int resolveWithinMinutes) {
        this.resolveWithinMinutes = resolveWithinMinutes;
    }
}
