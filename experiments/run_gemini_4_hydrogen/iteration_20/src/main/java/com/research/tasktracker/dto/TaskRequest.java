package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public class TaskRequest {

    @NotBlank(message = "Task title is required")
    @Size(max = 200, message = "Task title must not exceed 200 characters")
    private String title;

    @Size(max = 1000, message = "Task description must not exceed 1000 characters")
    private String description;

    private TaskStatus status;

    private TaskPriority priority;

    private LocalDate dueDate;

    @Email(message = "Assignee email must be a valid email address")
    @Size(max = 255, message = "Assignee email must not exceed 255 characters")
    private String assigneeEmail;

    @Positive(message = "Estimated hours must be greater than 0")
    private Double estimatedHours;

    private Long parentTaskId;

    private List<Long> blockerTaskIds;

    private Long sprintId;

    private List<Long> labelIds;

    @Size(max = 1000, message = "Resolution comment must not exceed 1000 characters")
    private String resolutionComment;

    @Valid
    private List<TaskChecklistItemDto> checklistItems;

    public TaskRequest() {
    }

    public TaskRequest(String title, String description, TaskStatus status, LocalDate dueDate, String assigneeEmail) {
        this(title, description, status, null, dueDate, assigneeEmail, null, null, null, null, null, null, null);
    }

    public TaskRequest(String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, String assigneeEmail) {
        this(title, description, status, priority, dueDate, assigneeEmail, null, null, null, null, null, null, null);
    }

    public TaskRequest(
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Long parentTaskId,
            List<Long> blockerTaskIds) {
        this(title, description, status, priority, dueDate, assigneeEmail, null, parentTaskId, blockerTaskIds, null, null, null, null);
    }

    public TaskRequest(
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Long parentTaskId,
            List<Long> blockerTaskIds) {
        this(title, description, status, priority, dueDate, assigneeEmail, estimatedHours, parentTaskId, blockerTaskIds, null, null, null, null);
    }

    public TaskRequest(
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Long parentTaskId,
            List<Long> blockerTaskIds,
            Long sprintId) {
        this(title, description, status, priority, dueDate, assigneeEmail, estimatedHours, parentTaskId, blockerTaskIds, sprintId, null, null, null);
    }

    public TaskRequest(
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Long parentTaskId,
            List<Long> blockerTaskIds,
            Long sprintId,
            List<Long> labelIds) {
        this(title, description, status, priority, dueDate, assigneeEmail, estimatedHours, parentTaskId, blockerTaskIds, sprintId, labelIds, null, null);
    }

    public TaskRequest(
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Long parentTaskId,
            List<Long> blockerTaskIds,
            Long sprintId,
            List<Long> labelIds,
            String resolutionComment) {
        this(title, description, status, priority, dueDate, assigneeEmail, estimatedHours, parentTaskId, blockerTaskIds, sprintId, labelIds, resolutionComment, null);
    }

    public TaskRequest(
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Long parentTaskId,
            List<Long> blockerTaskIds,
            Long sprintId,
            List<Long> labelIds,
            String resolutionComment,
            List<TaskChecklistItemDto> checklistItems) {
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
        this.estimatedHours = estimatedHours;
        this.parentTaskId = parentTaskId;
        this.blockerTaskIds = blockerTaskIds;
        this.sprintId = sprintId;
        this.labelIds = labelIds;
        this.resolutionComment = resolutionComment;
        this.checklistItems = checklistItems;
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
        this.blockerTaskIds = blockerTaskIds;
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
        this.labelIds = labelIds;
    }

    public String getResolutionComment() {
        return resolutionComment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.resolutionComment = resolutionComment;
    }

    public List<TaskChecklistItemDto> getChecklistItems() {
        return checklistItems;
    }

    public void setChecklistItems(List<TaskChecklistItemDto> checklistItems) {
        this.checklistItems = checklistItems;
    }
}