package com.research.tasktracker.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class RecurringTemplateTriggerResponse {

    private Long templateId;
    private Long projectId;
    private LocalDate triggerDate;
    private LocalDate nextRunDate;
    private LocalDateTime triggeredAt;
    private TaskResponse createdTask;

    public RecurringTemplateTriggerResponse() {
    }

    public RecurringTemplateTriggerResponse(
            Long templateId,
            Long projectId,
            LocalDate triggerDate,
            LocalDate nextRunDate,
            LocalDateTime triggeredAt,
            TaskResponse createdTask) {
        this.templateId = templateId;
        this.projectId = projectId;
        this.triggerDate = triggerDate;
        this.nextRunDate = nextRunDate;
        this.triggeredAt = triggeredAt;
        this.createdTask = createdTask;
    }

    public Long getTemplateId() {
        return templateId;
    }

    public void setTemplateId(Long templateId) {
        this.templateId = templateId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public LocalDate getTriggerDate() {
        return triggerDate;
    }

    public void setTriggerDate(LocalDate triggerDate) {
        this.triggerDate = triggerDate;
    }

    public LocalDate getNextRunDate() {
        return nextRunDate;
    }

    public void setNextRunDate(LocalDate nextRunDate) {
        this.nextRunDate = nextRunDate;
    }

    public LocalDateTime getTriggeredAt() {
        return triggeredAt;
    }

    public void setTriggeredAt(LocalDateTime triggeredAt) {
        this.triggeredAt = triggeredAt;
    }

    public TaskResponse getCreatedTask() {
        return createdTask;
    }

    public void setCreatedTask(TaskResponse createdTask) {
        this.createdTask = createdTask;
    }
}