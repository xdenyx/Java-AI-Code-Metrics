package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskStatus;
import java.time.LocalDateTime;

public class TaskStatusHistoryResponse {

    private Long id;
    private Long taskId;
    private TaskStatus fromStatus;
    private TaskStatus toStatus;
    private String changedByEmail;
    private String changedByRole;
    private String resolutionComment;
    private LocalDateTime changedAt;

    public TaskStatusHistoryResponse() {
    }

    public TaskStatusHistoryResponse(
            Long id,
            Long taskId,
            TaskStatus fromStatus,
            TaskStatus toStatus,
            String changedByEmail,
            String changedByRole,
            String resolutionComment,
            LocalDateTime changedAt) {
        this.id = id;
        this.taskId = taskId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedByEmail = changedByEmail;
        this.changedByRole = changedByRole;
        this.resolutionComment = resolutionComment;
        this.changedAt = changedAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public TaskStatus getFromStatus() {
        return fromStatus;
    }

    public void setFromStatus(TaskStatus fromStatus) {
        this.fromStatus = fromStatus;
    }

    public TaskStatus getToStatus() {
        return toStatus;
    }

    public void setToStatus(TaskStatus toStatus) {
        this.toStatus = toStatus;
    }

    public String getChangedByEmail() {
        return changedByEmail;
    }

    public void setChangedByEmail(String changedByEmail) {
        this.changedByEmail = changedByEmail;
    }

    public String getChangedByRole() {
        return changedByRole;
    }

    public void setChangedByRole(String changedByRole) {
        this.changedByRole = changedByRole;
    }

    public String getResolutionComment() {
        return resolutionComment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.resolutionComment = resolutionComment;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }

    public void setChangedAt(LocalDateTime changedAt) {
        this.changedAt = changedAt;
    }
}