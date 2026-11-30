package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TaskSnapshotDto {

    private Long originalId;

    @NotBlank(message = "Task title is required")
    @Size(max = 200, message = "Task title must not exceed 200 characters")
    private String title;

    @Size(max = 1000, message = "Task description must not exceed 1000 characters")
    private String description;

    private TaskStatus status;
    private TaskPriority priority;
    private LocalDate dueDate;
    private String assigneeEmail;

    @Positive(message = "Estimated hours must be greater than 0")
    private Double estimatedHours;

    @Size(max = 1000, message = "Resolution comment must not exceed 1000 characters")
    private String resolutionComment;

    private Long parentTaskOriginalId;
    private Long sprintOriginalId;
    private List<String> labelNames = new ArrayList<>();
    private List<Long> blockerTaskOriginalIds = new ArrayList<>();

    @Valid
    private List<TaskChecklistItemDto> checklistItems = new ArrayList<>();

    @Valid
    private List<TaskCommentSnapshotDto> comments = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime resolvedAt;

    public TaskSnapshotDto() {
    }

    public TaskSnapshotDto(
            Long originalId,
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            String resolutionComment,
            Long parentTaskOriginalId,
            Long sprintOriginalId,
            List<String> labelNames,
            List<Long> blockerTaskOriginalIds,
            List<TaskChecklistItemDto> checklistItems,
            List<TaskCommentSnapshotDto> comments,
            LocalDateTime createdAt,
            LocalDateTime startedAt,
            LocalDateTime resolvedAt) {
        this.originalId = originalId;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
        this.estimatedHours = estimatedHours;
        this.resolutionComment = resolutionComment;
        this.parentTaskOriginalId = parentTaskOriginalId;
        this.sprintOriginalId = sprintOriginalId;
        this.labelNames = labelNames != null ? new ArrayList<>(labelNames) : new ArrayList<>();
        this.blockerTaskOriginalIds = blockerTaskOriginalIds != null ? new ArrayList<>(blockerTaskOriginalIds) : new ArrayList<>();
        this.checklistItems = checklistItems != null ? new ArrayList<>(checklistItems) : new ArrayList<>();
        this.comments = comments != null ? new ArrayList<>(comments) : new ArrayList<>();
        this.createdAt = createdAt;
        this.startedAt = startedAt;
        this.resolvedAt = resolvedAt;
    }

    public Long getOriginalId() {
        return originalId;
    }

    public void setOriginalId(Long originalId) {
        this.originalId = originalId;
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

    public String getResolutionComment() {
        return resolutionComment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.resolutionComment = resolutionComment;
    }

    public Long getParentTaskOriginalId() {
        return parentTaskOriginalId;
    }

    public void setParentTaskOriginalId(Long parentTaskOriginalId) {
        this.parentTaskOriginalId = parentTaskOriginalId;
    }

    public Long getSprintOriginalId() {
        return sprintOriginalId;
    }

    public void setSprintOriginalId(Long sprintOriginalId) {
        this.sprintOriginalId = sprintOriginalId;
    }

    public List<String> getLabelNames() {
        return labelNames;
    }

    public void setLabelNames(List<String> labelNames) {
        this.labelNames = labelNames != null ? new ArrayList<>(labelNames) : new ArrayList<>();
    }

    public List<Long> getBlockerTaskOriginalIds() {
        return blockerTaskOriginalIds;
    }

    public void setBlockerTaskOriginalIds(List<Long> blockerTaskOriginalIds) {
        this.blockerTaskOriginalIds = blockerTaskOriginalIds != null ? new ArrayList<>(blockerTaskOriginalIds) : new ArrayList<>();
    }

    public List<TaskChecklistItemDto> getChecklistItems() {
        return checklistItems;
    }

    public void setChecklistItems(List<TaskChecklistItemDto> checklistItems) {
        this.checklistItems = checklistItems != null ? new ArrayList<>(checklistItems) : new ArrayList<>();
    }

    public List<TaskCommentSnapshotDto> getComments() {
        return comments;
    }

    public void setComments(List<TaskCommentSnapshotDto> comments) {
        this.comments = comments != null ? new ArrayList<>(comments) : new ArrayList<>();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }
}
