package com.research.tasktracker.dto;

import com.research.tasktracker.model.RecurrencePattern;
import com.research.tasktracker.model.TaskPriority;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class RecurringTaskTemplateResponse {

    private Long id;
    private Long projectId;
    private String projectName;
    private String name;
    private String taskTitle;
    private String taskDescription;
    private RecurrencePattern recurrencePattern;
    private int recurrenceInterval;
    private TaskPriority priority;
    private String assigneeEmail;
    private Double estimatedHours;
    private Integer dueInDays;
    private boolean active;
    private LocalDate nextRunDate;
    private LocalDateTime lastRunAt;
    private List<String> checklist = new ArrayList<String>();
    private List<Long> labelIds = new ArrayList<Long>();
    private List<LabelResponse> labels = new ArrayList<LabelResponse>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private int taskCount;

    public RecurringTaskTemplateResponse() {
    }

    public RecurringTaskTemplateResponse(Long id, Long projectId, String projectName, String name,
                                         String taskTitle, String taskDescription,
                                         RecurrencePattern recurrencePattern, int recurrenceInterval,
                                         TaskPriority priority, String assigneeEmail,
                                         Double estimatedHours, Integer dueInDays, boolean active,
                                         LocalDate nextRunDate, LocalDateTime lastRunAt,
                                         List<String> checklist, List<Long> labelIds,
                                         List<LabelResponse> labels, LocalDateTime createdAt,
                                         LocalDateTime updatedAt, int taskCount) {
        this.id = id;
        this.projectId = projectId;
        this.projectName = projectName;
        this.name = name;
        this.taskTitle = taskTitle;
        this.taskDescription = taskDescription;
        this.recurrencePattern = recurrencePattern;
        this.recurrenceInterval = recurrenceInterval;
        this.priority = priority;
        this.assigneeEmail = assigneeEmail;
        this.estimatedHours = estimatedHours;
        this.dueInDays = dueInDays;
        this.active = active;
        this.nextRunDate = nextRunDate;
        this.lastRunAt = lastRunAt;
        if (checklist != null) {
            this.checklist = checklist;
        }
        if (labelIds != null) {
            this.labelIds = labelIds;
        }
        if (labels != null) {
            this.labels = labels;
        }
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.taskCount = taskCount;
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

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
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

    public int getRecurrenceInterval() {
        return recurrenceInterval;
    }

    public void setRecurrenceInterval(int recurrenceInterval) {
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

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDate getNextRunDate() {
        return nextRunDate;
    }

    public void setNextRunDate(LocalDate nextRunDate) {
        this.nextRunDate = nextRunDate;
    }

    public LocalDateTime getLastRunAt() {
        return lastRunAt;
    }

    public void setLastRunAt(LocalDateTime lastRunAt) {
        this.lastRunAt = lastRunAt;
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

    public List<LabelResponse> getLabels() {
        return labels;
    }

    public void setLabels(List<LabelResponse> labels) {
        this.labels = labels != null ? labels : new ArrayList<LabelResponse>();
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

    public int getTaskCount() {
        return taskCount;
    }

    public void setTaskCount(int taskCount) {
        this.taskCount = taskCount;
    }
}
