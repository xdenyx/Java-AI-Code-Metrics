package com.research.tasktracker.dto;

import com.research.tasktracker.model.RecurrenceFrequency;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public class RecurringTaskTemplateRequest {

    @NotBlank(message = "Template title is required")
    @Size(max = 200, message = "Template title must not exceed 200 characters")
    private String title;

    @Size(max = 1000, message = "Template description must not exceed 1000 characters")
    private String description;

    @NotNull(message = "Recurrence frequency is required")
    private RecurrenceFrequency frequency;

    @Positive(message = "Interval value must be greater than 0")
    private Integer intervalValue;

    private TaskPriority priority;

    private TaskStatus defaultStatus;

    @Email(message = "Assignee email must be a valid email address")
    @Size(max = 255, message = "Assignee email must not exceed 255 characters")
    private String assigneeEmail;

    @Positive(message = "Estimated hours must be greater than 0")
    private Double estimatedHours;

    @Min(value = 0, message = "Due days offset must be 0 or greater")
    private Integer dueDaysOffset;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    private LocalDate endDate;

    private Boolean active;

    private List<String> checklistItems;

    private List<Long> labelIds;

    public RecurringTaskTemplateRequest() {
    }

    public RecurringTaskTemplateRequest(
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
            Boolean active,
            List<String> checklistItems,
            List<Long> labelIds) {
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
        this.active = active;
        this.checklistItems = checklistItems;
        this.labelIds = labelIds;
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

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public List<String> getChecklistItems() {
        return checklistItems;
    }

    public void setChecklistItems(List<String> checklistItems) {
        this.checklistItems = checklistItems;
    }

    public List<Long> getLabelIds() {
        return labelIds;
    }

    public void setLabelIds(List<Long> labelIds) {
        this.labelIds = labelIds;
    }
}