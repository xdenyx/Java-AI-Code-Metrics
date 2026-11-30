package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TaskResponse {

    private Long id;
    private Long projectId;
    private String title;
    private String description;
    private TaskStatus status;
    private TaskPriority priority;
    private LocalDate dueDate;
    private String assigneeEmail;
    private Double estimatedHours;
    private Double totalLoggedHours;
    private boolean overdue;
    private Long parentTaskId;
    private List<Long> subtaskIds = new ArrayList<>();
    private List<Long> blockerTaskIds = new ArrayList<>();
    private List<Long> blockingTaskIds = new ArrayList<>();
    private Long sprintId;
    private String sprintName;
    private List<Long> labelIds = new ArrayList<>();
    private List<LabelResponse> labels = new ArrayList<>();
    private String resolutionComment;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime deletedAt;
    private boolean slaBreached;
    private LocalDateTime slaBreachedAt;
    private Long recurringTemplateId;
    private List<TaskChecklistItemDto> checklistItems = new ArrayList<>();

    public TaskResponse() {
    }

    public TaskResponse(Long id, Long projectId, String title, String description, TaskStatus status, LocalDate dueDate, String assigneeEmail) {
        this(id, projectId, title, description, status, TaskPriority.MEDIUM, dueDate, assigneeEmail, false);
    }

    public TaskResponse(Long id, Long projectId, String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, String assigneeEmail, boolean overdue) {
        this(id, projectId, title, description, status, priority, dueDate, assigneeEmail, overdue, null, null, null, null);
    }

    public TaskResponse(
            Long id,
            Long projectId,
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            boolean overdue,
            Long parentTaskId,
            List<Long> subtaskIds,
            List<Long> blockerTaskIds,
            List<Long> blockingTaskIds) {
        this(id, projectId, title, description, status, priority, dueDate, assigneeEmail, null, 0.0, overdue, parentTaskId, subtaskIds, blockerTaskIds, blockingTaskIds, null, null, null, null, null);
    }

    public TaskResponse(
            Long id,
            Long projectId,
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Double totalLoggedHours,
            boolean overdue,
            Long parentTaskId,
            List<Long> subtaskIds,
            List<Long> blockerTaskIds,
            List<Long> blockingTaskIds) {
        this(id, projectId, title, description, status, priority, dueDate, assigneeEmail, estimatedHours, totalLoggedHours, overdue, parentTaskId, subtaskIds, blockerTaskIds, blockingTaskIds, null, null, null, null, null);
    }

    public TaskResponse(
            Long id,
            Long projectId,
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Double totalLoggedHours,
            boolean overdue,
            Long parentTaskId,
            List<Long> subtaskIds,
            List<Long> blockerTaskIds,
            List<Long> blockingTaskIds,
            Long sprintId,
            String sprintName) {
        this(id, projectId, title, description, status, priority, dueDate, assigneeEmail, estimatedHours, totalLoggedHours, overdue, parentTaskId, subtaskIds, blockerTaskIds, blockingTaskIds, sprintId, sprintName, null, null, null);
    }

    public TaskResponse(
            Long id,
            Long projectId,
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Double totalLoggedHours,
            boolean overdue,
            Long parentTaskId,
            List<Long> subtaskIds,
            List<Long> blockerTaskIds,
            List<Long> blockingTaskIds,
            Long sprintId,
            String sprintName,
            List<Long> labelIds,
            List<LabelResponse> labels) {
        this(id, projectId, title, description, status, priority, dueDate, assigneeEmail, estimatedHours, totalLoggedHours, overdue, parentTaskId, subtaskIds, blockerTaskIds, blockingTaskIds, sprintId, sprintName, labelIds, labels, null);
    }

    public TaskResponse(
            Long id,
            Long projectId,
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Double totalLoggedHours,
            boolean overdue,
            Long parentTaskId,
            List<Long> subtaskIds,
            List<Long> blockerTaskIds,
            List<Long> blockingTaskIds,
            Long sprintId,
            String sprintName,
            List<Long> labelIds,
            List<LabelResponse> labels,
            String resolutionComment) {
        this(id, projectId, title, description, status, priority, dueDate, assigneeEmail, estimatedHours, totalLoggedHours, overdue, parentTaskId, subtaskIds, blockerTaskIds, blockingTaskIds, sprintId, sprintName, labelIds, labels, resolutionComment, null, null, null, false, null);
    }

    public TaskResponse(
            Long id,
            Long projectId,
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Double totalLoggedHours,
            boolean overdue,
            Long parentTaskId,
            List<Long> subtaskIds,
            List<Long> blockerTaskIds,
            List<Long> blockingTaskIds,
            Long sprintId,
            String sprintName,
            List<Long> labelIds,
            List<LabelResponse> labels,
            String resolutionComment,
            LocalDateTime createdAt,
            LocalDateTime startedAt,
            LocalDateTime resolvedAt,
            boolean slaBreached,
            LocalDateTime slaBreachedAt) {
        this(id, projectId, title, description, status, priority, dueDate, assigneeEmail, estimatedHours, totalLoggedHours, overdue, parentTaskId, subtaskIds, blockerTaskIds, blockingTaskIds, sprintId, sprintName, labelIds, labels, resolutionComment, createdAt, startedAt, resolvedAt, slaBreached, slaBreachedAt, null, null);
    }

    public TaskResponse(
            Long id,
            Long projectId,
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Double totalLoggedHours,
            boolean overdue,
            Long parentTaskId,
            List<Long> subtaskIds,
            List<Long> blockerTaskIds,
            List<Long> blockingTaskIds,
            Long sprintId,
            String sprintName,
            List<Long> labelIds,
            List<LabelResponse> labels,
            String resolutionComment,
            LocalDateTime createdAt,
            LocalDateTime startedAt,
            LocalDateTime resolvedAt,
            boolean slaBreached,
            LocalDateTime slaBreachedAt,
            Long recurringTemplateId,
            List<TaskChecklistItemDto> checklistItems) {
        this(id, projectId, title, description, status, priority, dueDate, assigneeEmail, estimatedHours, totalLoggedHours, overdue, parentTaskId, subtaskIds, blockerTaskIds, blockingTaskIds, sprintId, sprintName, labelIds, labels, resolutionComment, createdAt, startedAt, resolvedAt, null, slaBreached, slaBreachedAt, recurringTemplateId, checklistItems);
    }

    public TaskResponse(
            Long id,
            Long projectId,
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            String assigneeEmail,
            Double estimatedHours,
            Double totalLoggedHours,
            boolean overdue,
            Long parentTaskId,
            List<Long> subtaskIds,
            List<Long> blockerTaskIds,
            List<Long> blockingTaskIds,
            Long sprintId,
            String sprintName,
            List<Long> labelIds,
            List<LabelResponse> labels,
            String resolutionComment,
            LocalDateTime createdAt,
            LocalDateTime startedAt,
            LocalDateTime resolvedAt,
            LocalDateTime deletedAt,
            boolean slaBreached,
            LocalDateTime slaBreachedAt,
            Long recurringTemplateId,
            List<TaskChecklistItemDto> checklistItems) {
        this.id = id;
        this.projectId = projectId;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
        this.estimatedHours = estimatedHours;
        this.totalLoggedHours = totalLoggedHours != null ? totalLoggedHours : 0.0;
        this.overdue = overdue;
        this.parentTaskId = parentTaskId;
        this.subtaskIds = subtaskIds != null ? new ArrayList<>(subtaskIds) : new ArrayList<>();
        this.blockerTaskIds = blockerTaskIds != null ? new ArrayList<>(blockerTaskIds) : new ArrayList<>();
        this.blockingTaskIds = blockingTaskIds != null ? new ArrayList<>(blockingTaskIds) : new ArrayList<>();
        this.sprintId = sprintId;
        this.sprintName = sprintName;
        this.labelIds = labelIds != null ? new ArrayList<>(labelIds) : new ArrayList<>();
        this.labels = labels != null ? new ArrayList<>(labels) : new ArrayList<>();
        this.resolutionComment = resolutionComment;
        this.createdAt = createdAt;
        this.startedAt = startedAt;
        this.resolvedAt = resolvedAt;
        this.deletedAt = deletedAt;
        this.slaBreached = slaBreached;
        this.slaBreachedAt = slaBreachedAt;
        this.recurringTemplateId = recurringTemplateId;
        this.checklistItems = checklistItems != null ? new ArrayList<>(checklistItems) : new ArrayList<>();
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

    public Double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(Double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public Double getTotalLoggedHours() {
        return totalLoggedHours;
    }

    public void setTotalLoggedHours(Double totalLoggedHours) {
        this.totalLoggedHours = totalLoggedHours;
    }

    public boolean isOverdue() {
        return overdue;
    }

    public void setOverdue(boolean overdue) {
        this.overdue = overdue;
    }

    public Long getParentTaskId() {
        return parentTaskId;
    }

    public void setParentTaskId(Long parentTaskId) {
        this.parentTaskId = parentTaskId;
    }

    public List<Long> getSubtaskIds() {
        return subtaskIds;
    }

    public void setSubtaskIds(List<Long> subtaskIds) {
        this.subtaskIds = subtaskIds != null ? new ArrayList<>(subtaskIds) : new ArrayList<>();
    }

    public List<Long> getBlockerTaskIds() {
        return blockerTaskIds;
    }

    public void setBlockerTaskIds(List<Long> blockerTaskIds) {
        this.blockerTaskIds = blockerTaskIds != null ? new ArrayList<>(blockerTaskIds) : new ArrayList<>();
    }

    public List<Long> getBlockingTaskIds() {
        return blockingTaskIds;
    }

    public void setBlockingTaskIds(List<Long> blockingTaskIds) {
        this.blockingTaskIds = blockingTaskIds != null ? new ArrayList<>(blockingTaskIds) : new ArrayList<>();
    }

    public Long getSprintId() {
        return sprintId;
    }

    public void setSprintId(Long sprintId) {
        this.sprintId = sprintId;
    }

    public String getSprintName() {
        return sprintName;
    }

    public void setSprintName(String sprintName) {
        this.sprintName = sprintName;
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

    public String getResolutionComment() {
        return resolutionComment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.resolutionComment = resolutionComment;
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

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }

    public boolean isSlaBreached() {
        return slaBreached;
    }

    public void setSlaBreached(boolean slaBreached) {
        this.slaBreached = slaBreached;
    }

    public LocalDateTime getSlaBreachedAt() {
        return slaBreachedAt;
    }

    public void setSlaBreachedAt(LocalDateTime slaBreachedAt) {
        this.slaBreachedAt = slaBreachedAt;
    }

    public Long getRecurringTemplateId() {
        return recurringTemplateId;
    }

    public void setRecurringTemplateId(Long recurringTemplateId) {
        this.recurringTemplateId = recurringTemplateId;
    }

    public List<TaskChecklistItemDto> getChecklistItems() {
        return checklistItems;
    }

    public void setChecklistItems(List<TaskChecklistItemDto> checklistItems) {
        this.checklistItems = checklistItems != null ? new ArrayList<>(checklistItems) : new ArrayList<>();
    }
}