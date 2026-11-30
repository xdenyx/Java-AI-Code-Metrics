package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.research.tasktracker.model.RecurrencePattern;
import com.research.tasktracker.model.TaskPriority;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class RecurringTaskTemplateRequest {

    private String name;

    @JsonAlias({"title"})
    private String taskTitle;

    @JsonAlias({"description"})
    private String taskDescription;

    @JsonAlias({"pattern", "frequency"})
    private RecurrencePattern recurrencePattern;

    @Min(value = 1, message = "Recurrence interval must be at least 1")
    @JsonAlias({"interval"})
    private Integer recurrenceInterval = 1;

    private TaskPriority priority = TaskPriority.MEDIUM;

    @Email(message = "Assignee must be a valid email")
    @JsonAlias({"assignee"})
    private String assigneeEmail;

    private Double estimatedHours = 0.0;

    @Min(value = 0, message = "dueInDays cannot be negative")
    private Integer dueInDays = 0;

    @JsonAlias({"enabled"})
    private Boolean active = true;

    @JsonAlias({"startDate", "firstRunDate"})
    private LocalDate nextRunDate;

    @JsonAlias({"checklistItems", "items"})
    private List<String> checklist = new ArrayList<String>();

    private List<Long> labelIds = new ArrayList<Long>();

    public RecurringTaskTemplateRequest() {
    }

    public RecurringTaskTemplateRequest(String name, String taskTitle, RecurrencePattern recurrencePattern) {
        this.name = name;
        this.taskTitle = taskTitle;
        this.recurrencePattern = recurrencePattern;
    }

    public RecurringTaskTemplateRequest(String name, String taskTitle, RecurrencePattern recurrencePattern, Integer recurrenceInterval, TaskPriority priority, String assigneeEmail, Double estimatedHours, Integer dueInDays, List<String> checklist) {
        this.name = name;
        this.taskTitle = taskTitle;
        this.recurrencePattern = recurrencePattern;
        this.recurrenceInterval = recurrenceInterval != null ? recurrenceInterval : 1;
        this.priority = priority != null ? priority : TaskPriority.MEDIUM;
        this.assigneeEmail = assigneeEmail;
        this.estimatedHours = estimatedHours != null ? estimatedHours : 0.0;
        this.dueInDays = dueInDays != null ? dueInDays : 0;
        if (checklist != null) {
            this.checklist = checklist;
        }
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public void setTaskTitle(String taskTitle) {
        this.taskTitle = taskTitle;
    }

    public String getTaskDescription() {
        return taskDescription;
    }

    public void setTaskDescription(String taskDescription) {
        this.taskDescription = taskDescription;
    }

    public RecurrencePattern getRecurrencePattern() {
        return recurrencePattern;
    }

    public void setRecurrencePattern(RecurrencePattern recurrencePattern) {
        this.recurrencePattern = recurrencePattern;
    }

    public Integer getRecurrenceInterval() {
        return recurrenceInterval;
    }

    public void setRecurrenceInterval(Integer recurrenceInterval) {
        this.recurrenceInterval = recurrenceInterval;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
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

    public Integer getDueInDays() {
        return dueInDays;
    }

    public void setDueInDays(Integer dueInDays) {
        this.dueInDays = dueInDays;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public LocalDate getNextRunDate() {
        return nextRunDate;
    }

    public void setNextRunDate(LocalDate nextRunDate) {
        this.nextRunDate = nextRunDate;
    }

    public List<String> getChecklist() {
        return checklist;
    }

    public void setChecklist(List<String> checklist) {
        this.checklist = checklist != null ? checklist : new ArrayList<String>();
    }

    public List<Long> getLabelIds() {
        return labelIds;
    }

    public void setLabelIds(List<Long> labelIds) {
        this.labelIds = labelIds != null ? labelIds : new ArrayList<Long>();
    }
}
