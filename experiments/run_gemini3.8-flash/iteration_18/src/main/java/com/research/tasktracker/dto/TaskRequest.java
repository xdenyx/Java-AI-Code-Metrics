package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TaskRequest {

    @NotBlank(message = "Task title is required")
    @Size(max = 255, message = "Task title cannot exceed 255 characters")
    private String title;

    @Size(max = 2000, message = "Task description cannot exceed 2000 characters")
    private String description;

    private TaskStatus status;

    private TaskPriority priority;

    private LocalDate dueDate;

    @Email(message = "Assignee must be a valid email")
    private String assigneeEmail;

    private Double estimatedHours;

    private Long parentTaskId;

    private List<Long> blockerTaskIds = new ArrayList<Long>();

    private Long sprintId;

    private List<Long> labelIds = new ArrayList<Long>();

    private List<String> labels = new ArrayList<String>();

    @JsonAlias({"resolutionComment", "statusComment", "reason"})
    private String comment;

    @JsonAlias({"checklistItems", "items"})
    private List<String> checklist = new ArrayList<String>();

    public TaskRequest() {
    }

    public TaskRequest(String title, String description, TaskStatus status, LocalDate dueDate, String assigneeEmail) {
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = TaskPriority.MEDIUM;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
    }

    public TaskRequest(String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, String assigneeEmail) {
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority != null ? priority : TaskPriority.MEDIUM;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
    }

    public TaskRequest(String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, String assigneeEmail, Long parentTaskId) {
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority != null ? priority : TaskPriority.MEDIUM;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
        this.parentTaskId = parentTaskId;
    }

    public TaskRequest(String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, String assigneeEmail, Long parentTaskId, List<Long> blockerTaskIds) {
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority != null ? priority : TaskPriority.MEDIUM;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
        this.parentTaskId = parentTaskId;
        if (blockerTaskIds != null) {
            this.blockerTaskIds = blockerTaskIds;
        }
    }

    public TaskRequest(String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, String assigneeEmail, Long parentTaskId, List<Long> blockerTaskIds, Double estimatedHours) {
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority != null ? priority : TaskPriority.MEDIUM;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
        this.parentTaskId = parentTaskId;
        if (blockerTaskIds != null) {
            this.blockerTaskIds = blockerTaskIds;
        }
        this.estimatedHours = estimatedHours;
    }

    public TaskRequest(String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, String assigneeEmail, String comment) {
        this(title, description, status, priority, dueDate, assigneeEmail);
        this.comment = comment;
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

    public Double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(Double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public Long getParentTaskId() {
        return parentTaskId;
    }

    public void setParentTaskId(Long parentTaskId) {
        this.parentTaskId = parentTaskId;
    }

    public List<Long> getBlockerTaskIds() {
        return blockerTaskIds;
    }

    public void setBlockerTaskIds(List<Long> blockerTaskIds) {
        this.blockerTaskIds = blockerTaskIds != null ? blockerTaskIds : new ArrayList<Long>();
    }

    public Long getSprintId() {
        return sprintId;
    }

    public void setSprintId(Long sprintId) {
        this.sprintId = sprintId;
    }

    public List<Long> getLabelIds() {
        return labelIds;
    }

    public void setLabelIds(List<Long> labelIds) {
        this.labelIds = labelIds != null ? labelIds : new ArrayList<Long>();
    }

    public List<String> getLabels() {
        return labels;
    }

    public void setLabels(List<String> labels) {
        this.labels = labels != null ? labels : new ArrayList<String>();
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public String getResolutionComment() {
        return comment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.comment = resolutionComment;
    }

    public List<String> getChecklist() {
        return checklist;
    }

    public void setChecklist(List<String> checklist) {
        this.checklist = checklist != null ? checklist : new ArrayList<String>();
    }
}
