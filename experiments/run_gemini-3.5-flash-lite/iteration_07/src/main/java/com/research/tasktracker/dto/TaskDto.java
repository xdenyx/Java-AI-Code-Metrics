package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;

public class TaskDto {

    private Long id;
    private Long projectId;

    @NotBlank(message = "Task title is required")
    private String title;

    private String description;
    private TaskStatus status;
    private TaskPriority priority;
    private LocalDate dueDate;
    private String assigneeEmail;
    private boolean overdue;

    public TaskDto() {
    }

    public TaskDto(Long id, Long projectId, String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, String assigneeEmail, boolean overdue) {
        this.id = id;
        this.projectId = projectId;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
        this.overdue = overdue;
    }

    public static TaskDto fromEntity(com.research.tasktracker.model.Task task) {
        Long pId = task.getProject() != null ? task.getProject().getId() : null;
        return new TaskDto(
                task.getId(),
                pId,
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                task.getAssigneeEmail(),
                task.isOverdue()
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

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public boolean isOverdue() {
        return overdue;
    }

    public void setOverdue(boolean overdue) {
        this.overdue = overdue;
    }
}
