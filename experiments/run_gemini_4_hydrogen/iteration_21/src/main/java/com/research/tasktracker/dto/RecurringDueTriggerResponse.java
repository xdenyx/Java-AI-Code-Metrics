package com.research.tasktracker.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class RecurringDueTriggerResponse {

    private Long projectId;
    private LocalDate referenceDate;
    private int evaluatedTemplateCount;
    private int triggeredCount;
    private List<Long> triggeredTemplateIds = new ArrayList<>();
    private List<TaskResponse> createdTasks = new ArrayList<>();

    public RecurringDueTriggerResponse() {
    }

    public RecurringDueTriggerResponse(
            Long projectId,
            LocalDate referenceDate,
            int evaluatedTemplateCount,
            int triggeredCount,
            List<Long> triggeredTemplateIds,
            List<TaskResponse> createdTasks) {
        this.projectId = projectId;
        this.referenceDate = referenceDate;
        this.evaluatedTemplateCount = evaluatedTemplateCount;
        this.triggeredCount = triggeredCount;
        this.triggeredTemplateIds = triggeredTemplateIds != null ? new ArrayList<>(triggeredTemplateIds) : new ArrayList<>();
        this.createdTasks = createdTasks != null ? new ArrayList<>(createdTasks) : new ArrayList<>();
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public LocalDate getReferenceDate() {
        return referenceDate;
    }

    public void setReferenceDate(LocalDate referenceDate) {
        this.referenceDate = referenceDate;
    }

    public int getEvaluatedTemplateCount() {
        return evaluatedTemplateCount;
    }

    public void setEvaluatedTemplateCount(int evaluatedTemplateCount) {
        this.evaluatedTemplateCount = evaluatedTemplateCount;
    }

    public int getTriggeredCount() {
        return triggeredCount;
    }

    public void setTriggeredCount(int triggeredCount) {
        this.triggeredCount = triggeredCount;
    }

    public List<Long> getTriggeredTemplateIds() {
        return triggeredTemplateIds;
    }

    public void setTriggeredTemplateIds(List<Long> triggeredTemplateIds) {
        this.triggeredTemplateIds = triggeredTemplateIds != null ? new ArrayList<>(triggeredTemplateIds) : new ArrayList<>();
    }

    public List<TaskResponse> getCreatedTasks() {
        return createdTasks;
    }

    public void setCreatedTasks(List<TaskResponse> createdTasks) {
        this.createdTasks = createdTasks != null ? new ArrayList<>(createdTasks) : new ArrayList<>();
    }
}