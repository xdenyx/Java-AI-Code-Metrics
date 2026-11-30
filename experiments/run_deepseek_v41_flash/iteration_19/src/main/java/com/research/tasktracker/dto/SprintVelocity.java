package com.research.tasktracker.dto;

public class SprintVelocity {

    private Long sprintId;
    private String sprintName;
    private int completedTasks;
    private int totalTasks;

    public SprintVelocity() {
    }

    public SprintVelocity(Long sprintId, String sprintName, int completedTasks, int totalTasks) {
        this.sprintId = sprintId;
        this.sprintName = sprintName;
        this.completedTasks = completedTasks;
        this.totalTasks = totalTasks;
    }

    public Long getSprintId() {
        return sprintId;
    }

    public void setSprintId(Long sprintId) {
        this.sprintId = sprintId;
    }

    public String getSprintName() {
        return sprintName;
    }

    public void setSprintName(String sprintName) {
        this.sprintName = sprintName;
    }

    public int getCompletedTasks() {
        return completedTasks;
    }

    public void setCompletedTasks(int completedTasks) {
        this.completedTasks = completedTasks;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }
}
