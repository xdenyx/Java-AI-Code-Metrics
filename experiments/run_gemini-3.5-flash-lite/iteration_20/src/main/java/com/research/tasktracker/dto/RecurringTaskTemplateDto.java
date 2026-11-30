package com.research.tasktracker.dto;

import com.research.tasktracker.model.RecurrenceFrequency;
import com.research.tasktracker.model.RecurringTaskTemplate;
import com.research.tasktracker.model.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class RecurringTaskTemplateDto {

    private Long id;
    private Long projectId;

    @NotBlank(message = "Template title is required")
    private String title;

    private String description;

    @NotNull(message = "Priority is required")
    private TaskPriority priority;

    private String assigneeEmail;
    private Double estimatedHours;

    @NotNull(message = "Frequency is required")
    private RecurrenceFrequency frequency;

    @NotNull(message = "Next trigger date is required")
    private LocalDate nextTriggerDate;

    private LocalDate endDate;
    private boolean active;
    private LocalDateTime createdAt;

    public RecurringTaskTemplateDto() {
        this.active = true;
    }

    public RecurringTaskTemplateDto(Long id, Long projectId, String title, String description, TaskPriority priority, String assigneeEmail, Double estimatedHours, RecurrenceFrequency frequency, LocalDate nextTriggerDate, LocalDate endDate, boolean active, LocalDateTime createdAt) {
        this.id = id;
        this.projectId = projectId;
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.assigneeEmail = assigneeEmail;
        this.estimatedHours = estimatedHours;
        this.frequency = frequency;
        this.nextTriggerDate = nextTriggerDate;
        this.endDate = endDate;
        this.active = active;
        this.createdAt = createdAt;
    }

    public static RecurringTaskTemplateDto fromEntity(RecurringTaskTemplate template) {
        Long pId = template.getProject() != null ? template.getProject().getId() : null;
        return new RecurringTaskTemplateDto(
                template.getId(),
                pId,
                template.getTitle(),
                template.getDescription(),
                template.getPriority(),
                template.getAssigneeEmail(),
                template.getEstimatedHours(),
                template.getFrequency(),
                template.getNextTriggerDate(),
                template.getEndDate(),
                template.isActive(),
                template.getCreatedAt()
        );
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

    public RecurrenceFrequency getFrequency() {
        return frequency;
    }

    public void setFrequency(RecurrenceFrequency frequency) {
        this.frequency = frequency;
    }

    public LocalDate getNextTriggerDate() {
        return nextTriggerDate;
    }

    public void setNextTriggerDate(LocalDate nextTriggerDate) {
        this.nextTriggerDate = nextTriggerDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
