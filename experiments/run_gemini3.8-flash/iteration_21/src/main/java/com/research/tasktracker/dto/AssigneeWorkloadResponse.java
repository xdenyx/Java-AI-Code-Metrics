package com.research.tasktracker.dto;

import java.util.LinkedHashMap;
import java.util.Map;

public class AssigneeWorkloadResponse {

    private String assigneeEmail;
    private String assigneeUsername;
    private int totalTasks;
    private int openTasks;
    private int completedTasks;
    private int overdueTasks;
    private Double totalEstimatedHours;
    private Double totalLoggedHours;
    private Double remainingHours;
    private Map<String, Integer> tasksByStatus = new LinkedHashMap<String, Integer>();
    private Map<String, Integer> tasksByPriority = new LinkedHashMap<String, Integer>();

    public AssigneeWorkloadResponse() {
    }

    public AssigneeWorkloadResponse(String assigneeEmail, String assigneeUsername, int totalTasks, int openTasks, int completedTasks, int overdueTasks, Double totalEstimatedHours, Double totalLoggedHours, Double remainingHours, Map<String, Integer> tasksByStatus, Map<String, Integer> tasksByPriority) {
        this.assigneeEmail = assigneeEmail;
        this.assigneeUsername = assigneeUsername;
        this.totalTasks = totalTasks;
        this.openTasks = openTasks;
        this.completedTasks = completedTasks;
        this.overdueTasks = overdueTasks;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
        this.remainingHours = remainingHours;
        if (tasksByStatus != null) {
            this.tasksByStatus = tasksByStatus;
        }
        if (tasksByPriority != null) {
            this.tasksByPriority = tasksByPriority;
        }
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public String getAssigneeUsername() {
        return assigneeUsername;
    }

    public void setAssigneeUsername(String assigneeUsername) {
        this.assigneeUsername = assigneeUsername;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getOpenTasks() {
        return openTasks;
    }

    public void setOpenTasks(int openTasks) {
        this.openTasks = openTasks;
    }

    public int getCompletedTasks() {
        return completedTasks;
    }

    public void setCompletedTasks(int completedTasks) {
        this.completedTasks = completedTasks;
    }

    public int getOverdueTasks() {
        return overdueTasks;
    }

    public void setOverdueTasks(int overdueTasks) {
        this.overdueTasks = overdueTasks;
    }

    public Double getTotalEstimatedHours() {
        return totalEstimatedHours;
    }

    public void setTotalEstimatedHours(Double totalEstimatedHours) {
        this.totalEstimatedHours = totalEstimatedHours;
    }

    public Double getTotalLoggedHours() {
        return totalLoggedHours;
    }

    public void setTotalLoggedHours(Double totalLoggedHours) {
        this.totalLoggedHours = totalLoggedHours;
    }

    public Double getRemainingHours() {
        return remainingHours;
    }

    public void setRemainingHours(Double remainingHours) {
        this.remainingHours = remainingHours;
    }

    public Map<String, Integer> getTasksByStatus() {
        return tasksByStatus;
    }

    public void setTasksByStatus(Map<String, Integer> tasksByStatus) {
        this.tasksByStatus = tasksByStatus != null ? tasksByStatus : new LinkedHashMap<String, Integer>();
    }

    public Map<String, Integer> getTasksByPriority() {
        return tasksByPriority;
    }

    public void setTasksByPriority(Map<String, Integer> tasksByPriority) {
        this.tasksByPriority = tasksByPriority != null ? tasksByPriority : new LinkedHashMap<String, Integer>();
    }
}
