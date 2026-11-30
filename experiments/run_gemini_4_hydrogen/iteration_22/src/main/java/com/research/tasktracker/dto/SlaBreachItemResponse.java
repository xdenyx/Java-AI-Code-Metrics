package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import java.time.LocalDateTime;

public class SlaBreachItemResponse {

    private Long taskId;
    private Long projectId;
    private String taskTitle;
    private String breachReason;
    private TaskPriority previousPriority;
    private TaskPriority newPriority;
    private String previousAssigneeEmail;
    private String newAssigneeEmail;
    private boolean escalated;
    private boolean reassigned;
    private LocalDateTime breachedAt;

    public SlaBreachItemResponse() {
    }

    public SlaBreachItemResponse(
            Long taskId,
            Long projectId,
            String taskTitle,
            String breachReason,
            TaskPriority previousPriority,
            TaskPriority newPriority,
            String previousAssigneeEmail,
            String newAssigneeEmail,
            boolean escalated,
            boolean reassigned,
            LocalDateTime breachedAt) {
        this.taskId = taskId;
        this.projectId = projectId;
        this.taskTitle = taskTitle;
        this.breachReason = breachReason;
        this.previousPriority = previousPriority;
        this.newPriority = newPriority;
        this.previousAssigneeEmail = previousAssigneeEmail;
        this.newAssigneeEmail = newAssigneeEmail;
        this.escalated = escalated;
        this.reassigned = reassigned;
        this.breachedAt = breachedAt;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public void setTaskTitle(String taskTitle) {
        this.taskTitle = taskTitle;
    }

    public String getBreachReason() {
        return breachReason;
    }

    public void setBreachReason(String breachReason) {
        this.breachReason = breachReason;
    }

    public TaskPriority getPreviousPriority() {
        return previousPriority;
    }

    public void setPreviousPriority(TaskPriority previousPriority) {
        this.previousPriority = previousPriority;
    }

    public TaskPriority getNewPriority() {
        return newPriority;
    }

    public void setNewPriority(TaskPriority newPriority) {
        this.newPriority = newPriority;
    }

    public String getPreviousAssigneeEmail() {
        return previousAssigneeEmail;
    }

    public void setPreviousAssigneeEmail(String previousAssigneeEmail) {
        this.previousAssigneeEmail = previousAssigneeEmail;
    }

    public String getNewAssigneeEmail() {
        return newAssigneeEmail;
    }

    public void setNewAssigneeEmail(String newAssigneeEmail) {
        this.newAssigneeEmail = newAssigneeEmail;
    }

    public boolean isEscalated() {
        return escalated;
    }

    public void setEscalated(boolean escalated) {
        this.escalated = escalated;
    }

    public boolean isReassigned() {
        return reassigned;
    }

    public void setReassigned(boolean reassigned) {
        this.reassigned = reassigned;
    }

    public LocalDateTime getBreachedAt() {
        return breachedAt;
    }

    public void setBreachedAt(LocalDateTime breachedAt) {
        this.breachedAt = breachedAt;
    }
}
