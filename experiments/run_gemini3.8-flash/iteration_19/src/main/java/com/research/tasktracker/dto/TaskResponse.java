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
    private boolean overdue;
    private Double estimatedHours = 0.0;
    private Double loggedHours = 0.0;
    private String resolutionComment;
    private Long parentTaskId;
    private List<Long> subtaskIds = new ArrayList<Long>();
    private List<Long> blockerTaskIds = new ArrayList<Long>();
    private Long sprintId;
    private Long recurringTemplateId;
    private List<LabelResponse> labels = new ArrayList<LabelResponse>();
    private List<Long> labelIds = new ArrayList<Long>();
    private List<AttachmentResponse> attachments = new ArrayList<AttachmentResponse>();
    private int attachmentCount = 0;
    private List<ChecklistItemResponse> checklist = new ArrayList<ChecklistItemResponse>();
    private boolean slaBreached = false;
    private boolean escalated = false;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime escalatedAt;

    public TaskResponse() {
    }

    public TaskResponse(Long id, Long projectId, String title, String description, TaskStatus status, LocalDate dueDate, String assigneeEmail) {
        this.id = id;
        this.projectId = projectId;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = TaskPriority.MEDIUM;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
        this.overdue = false;
    }

    public TaskResponse(Long id, Long projectId, String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, String assigneeEmail, boolean overdue) {
        this.id = id;
        this.projectId = projectId;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority != null ? priority : TaskPriority.MEDIUM;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
        this.overdue = overdue;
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

    public boolean getOverdue() {
        return overdue;
    }

    public void setOverdue(boolean overdue) {
        this.overdue = overdue;
    }

    public Double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(Double estimatedHours) {
        this.estimatedHours = estimatedHours != null ? estimatedHours : 0.0;
    }

    public Double getLoggedHours() {
        return loggedHours;
    }

    public void setLoggedHours(Double loggedHours) {
        this.loggedHours = loggedHours != null ? loggedHours : 0.0;
    }

    public Double getTotalLoggedHours() {
        return loggedHours;
    }

    public void setTotalLoggedHours(Double totalLoggedHours) {
        this.loggedHours = totalLoggedHours != null ? totalLoggedHours : 0.0;
    }

    public String getResolutionComment() {
        return resolutionComment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.resolutionComment = resolutionComment;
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
        this.subtaskIds = subtaskIds != null ? subtaskIds : new ArrayList<Long>();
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

    public Long getRecurringTemplateId() {
        return recurringTemplateId;
    }

    public void setRecurringTemplateId(Long recurringTemplateId) {
        this.recurringTemplateId = recurringTemplateId;
    }

    public List<LabelResponse> getLabels() {
        return labels;
    }

    public void setLabels(List<LabelResponse> labels) {
        this.labels = labels != null ? labels : new ArrayList<LabelResponse>();
    }

    public List<Long> getLabelIds() {
        return labelIds;
    }

    public void setLabelIds(List<Long> labelIds) {
        this.labelIds = labelIds != null ? labelIds : new ArrayList<Long>();
    }

    public List<AttachmentResponse> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<AttachmentResponse> attachments) {
        this.attachments = attachments != null ? attachments : new ArrayList<AttachmentResponse>();
        this.attachmentCount = this.attachments.size();
    }

    public int getAttachmentCount() {
        return attachmentCount;
    }

    public void setAttachmentCount(int attachmentCount) {
        this.attachmentCount = attachmentCount;
    }

    public List<ChecklistItemResponse> getChecklist() {
        return checklist;
    }

    public void setChecklist(List<ChecklistItemResponse> checklist) {
        this.checklist = checklist != null ? checklist : new ArrayList<ChecklistItemResponse>();
    }

    public List<String> getChecklistItems() {
        List<String> items = new ArrayList<String>();
        if (this.checklist != null) {
            for (ChecklistItemResponse c : this.checklist) {
                items.add(c.getItem());
            }
        }
        return items;
    }

    public boolean isSlaBreached() {
        return slaBreached;
    }

    public void setSlaBreached(boolean slaBreached) {
        this.slaBreached = slaBreached;
    }

    public boolean isEscalated() {
        return escalated;
    }

    public void setEscalated(boolean escalated) {
        this.escalated = escalated;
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

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public LocalDateTime getEscalatedAt() {
        return escalatedAt;
    }

    public void setEscalatedAt(LocalDateTime escalatedAt) {
        this.escalatedAt = escalatedAt;
    }
}
