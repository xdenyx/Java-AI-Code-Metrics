package com.research.tasktracker.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TaskCommentResponse {

    private Long id;
    private Long taskId;
    private Long projectId;
    private String authorEmail;
    private String authorName;
    private String content;
    private List<String> mentionedEmails = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;

    public TaskCommentResponse() {
    }

    public TaskCommentResponse(
            Long id,
            Long taskId,
            Long projectId,
            String authorEmail,
            String authorName,
            String content,
            List<String> mentionedEmails,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this(id, taskId, projectId, authorEmail, authorName, content, mentionedEmails, createdAt, updatedAt, null);
    }

    public TaskCommentResponse(
            Long id,
            Long taskId,
            Long projectId,
            String authorEmail,
            String authorName,
            String content,
            List<String> mentionedEmails,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime deletedAt) {
        this.id = id;
        this.taskId = taskId;
        this.projectId = projectId;
        this.authorEmail = authorEmail;
        this.authorName = authorName;
        this.content = content;
        this.mentionedEmails = mentionedEmails != null ? new ArrayList<>(mentionedEmails) : new ArrayList<>();
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.deletedAt = deletedAt;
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

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getAuthorEmail() {
        return authorEmail;
    }

    public void setAuthorEmail(String authorEmail) {
        this.authorEmail = authorEmail;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String authorName) {
        this.authorName = authorName;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public List<String> getMentionedEmails() {
        return mentionedEmails;
    }

    public void setMentionedEmails(List<String> mentionedEmails) {
        this.mentionedEmails = mentionedEmails != null ? new ArrayList<>(mentionedEmails) : new ArrayList<>();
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

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }
}