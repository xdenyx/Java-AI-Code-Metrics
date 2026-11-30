package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskComment;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

public class TaskCommentDto {

    private Long id;
    private Long taskId;
    private String authorEmail;

    @NotBlank(message = "Comment content is required")
    private String content;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public TaskCommentDto() {
    }

    public TaskCommentDto(Long id, Long taskId, String authorEmail, String content, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.taskId = taskId;
        this.authorEmail = authorEmail;
        this.content = content;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static TaskCommentDto fromEntity(TaskComment comment) {
        Long tId = comment.getTask() != null ? comment.getTask().getId() : null;
        return new TaskCommentDto(
                comment.getId(),
                tId,
                comment.getAuthorEmail(),
                comment.getContent(),
                comment.getCreatedAt(),
                comment.getUpdatedAt()
        );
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

    public String getAuthorEmail() {
        return authorEmail;
    }

    public void setAuthorEmail(String authorEmail) {
        this.authorEmail = authorEmail;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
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
}
