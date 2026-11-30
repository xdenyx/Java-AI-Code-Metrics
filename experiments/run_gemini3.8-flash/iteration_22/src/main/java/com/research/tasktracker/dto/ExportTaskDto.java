package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ExportTaskDto {

    private Long id;
    private String title;
    private String description;
    private TaskStatus status;
    private TaskPriority priority;
    private LocalDate dueDate;
    private String assigneeEmail;
    private Double estimatedHours;
    private String resolutionComment;
    private Long sprintId;
    private String sprintName;
    private Long parentTaskId;
    private String parentTaskTitle;
    private List<String> labelNames = new ArrayList<String>();
    private List<Long> blockerTaskIds = new ArrayList<Long>();
    private List<String> blockerTaskTitles = new ArrayList<String>();
    private List<ExportChecklistItemDto> checklist = new ArrayList<ExportChecklistItemDto>();
    private List<ExportCommentDto> comments = new ArrayList<ExportCommentDto>();
    private List<ExportWorkLogDto> workLogs = new ArrayList<ExportWorkLogDto>();

    public ExportTaskDto() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public Long getParentTaskId() {
        return parentTaskId;
    }

    public void setParentTaskId(Long parentTaskId) {
        this.parentTaskId = parentTaskId;
    }

    public String getParentTaskTitle() {
        return parentTaskTitle;
    }

    public void setParentTaskTitle(String parentTaskTitle) {
        this.parentTaskTitle = parentTaskTitle;
    }

    public List<String> getLabelNames() {
        return labelNames;
    }

    public void setLabelNames(List<String> labelNames) {
        this.labelNames = labelNames != null ? labelNames : new ArrayList<String>();
    }

    public List<Long> getBlockerTaskIds() {
        return blockerTaskIds;
    }

    public void setBlockerTaskIds(List<Long> blockerTaskIds) {
        this.blockerTaskIds = blockerTaskIds != null ? blockerTaskIds : new ArrayList<Long>();
    }

    public List<String> getBlockerTaskTitles() {
        return blockerTaskTitles;
    }

    public void setBlockerTaskTitles(List<String> blockerTaskTitles) {
        this.blockerTaskTitles = blockerTaskTitles != null ? blockerTaskTitles : new ArrayList<String>();
    }

    public List<ExportChecklistItemDto> getChecklist() {
        return checklist;
    }

    public void setChecklist(List<ExportChecklistItemDto> checklist) {
        this.checklist = checklist != null ? checklist : new ArrayList<ExportChecklistItemDto>();
    }

    public List<ExportCommentDto> getComments() {
        return comments;
    }

    public void setComments(List<ExportCommentDto> comments) {
        this.comments = comments != null ? comments : new ArrayList<ExportCommentDto>();
    }

    public List<ExportWorkLogDto> getWorkLogs() {
        return workLogs;
    }

    public void setWorkLogs(List<ExportWorkLogDto> workLogs) {
        this.workLogs = workLogs != null ? workLogs : new ArrayList<ExportWorkLogDto>();
    }
}
