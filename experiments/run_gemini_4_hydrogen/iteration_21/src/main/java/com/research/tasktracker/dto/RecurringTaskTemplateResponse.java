package com.research.tasktracker.dto;

import com.research.tasktracker.model.RecurrenceFrequency;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class RecurringTaskTemplateResponse {

    private Long id;
    private Long projectId;
    private String title;
    private String description;
    private RecurrenceFrequency frequency;
    private Integer intervalValue;
    private TaskPriority priority;
    private TaskStatus defaultStatus;
    private String assigneeEmail;
    private Double estimatedHours;
    private Integer dueDaysOffset;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDate nextRunDate;
    private LocalDateTime lastTriggeredAt;
    private boolean active;
    private List<String> checklistItems = new ArrayList<>();
    private List<Long> labelIds = new ArrayList<>();
    private List<LabelResponse> labels = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public RecurringTaskTemplateResponse() {
    }

    public RecurringTaskTemplateResponse(
            Long id,
            Long projectId,
            String title,
            String description,
            RecurrenceFrequency frequency,
            Integer intervalValue,
            TaskPriority priority,
            TaskStatus defaultStatus,
            String assigneeEmail,
            Double estimatedHours,
            Integer dueDaysOffset,
            LocalDate startDate,
            LocalDate endDate,
            LocalDate nextRunDate,
            LocalDateTime lastTriggeredAt,
            boolean active,
            List<String> checklistItems,
            List<Long> labelIds,
            List<LabelResponse> labels,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this.id = id;
        this.projectId = projectId;
        this.title = title;
        this.description = description;
        this.frequency = frequency;
        this.intervalValue = intervalValue;
        this.priority = priority;
        this.defaultStatus = defaultStatus;
        this.assigneeEmail = assigneeEmail;
        this.estimatedHours = estimatedHours;
        this.dueDaysOffset = dueDaysOffset;
        this.startDate = startDate;
        this.endDate = endDate;
        this.nextRunDate = nextRunDate;
        this.lastTriggeredAt = lastTriggeredAt;
        this.active = active;
        this.checklistItems = checklistItems != null ? new ArrayList<>(checklistItems) : new ArrayList<>();
        this.labelIds = labelIds != null ? new ArrayList<>(labelIds) : new ArrayList<>();
        this.labels = labels != null ? new ArrayList<>(labels) : new ArrayList<>();
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public RecurrenceFrequency getFrequency() {
        return frequency;
    }

    public void setFrequency(RecurrenceFrequency frequency) {
        this.frequency = frequency;
    }

    public Integer getIntervalValue() {
        return intervalValue;
    }

    public void setIntervalValue(Integer intervalValue) {
        this.intervalValue = intervalValue;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public TaskStatus getDefaultStatus() {
        return defaultStatus;
    }

    public void setDefaultStatus(TaskStatus defaultStatus) {
        this.defaultStatus = defaultStatus;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public Double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(Double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public Integer getDueDaysOffset() {
        return dueDaysOffset;
    }

    public void setDueDaysOffset(Integer dueDaysOffset) {
        this.dueDaysOffset = dueDaysOffset;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public LocalDate getNextRunDate() {
        return nextRunDate;
    }

    public void setNextRunDate(LocalDate nextRunDate) {
        this.nextRunDate = nextRunDate;
    }

    public LocalDateTime getLastTriggeredAt() {
        return lastTriggeredAt;
    }

    public void setLastTriggeredAt(LocalDateTime lastTriggeredAt) {
        this.lastTriggeredAt = lastTriggeredAt;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public List<String> getChecklistItems() {
        return checklistItems;
    }

    public void setChecklistItems(List<String> checklistItems) {
        this.checklistItems = checklistItems != null ? new ArrayList<>(checklistItems) : new ArrayList<>();
    }

    public List<Long> getLabelIds() {
        return labelIds;
    }

    public void setLabelIds(List<Long> labelIds) {
        this.labelIds = labelIds != null ? new ArrayList<>(labelIds) : new ArrayList<>();
    }

    public List<LabelResponse> getLabels() {
        return labels;
    }

    public void setLabels(List<LabelResponse> labels) {
        this.labels = labels != null ? new ArrayList<>(labels) : new ArrayList<>();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}