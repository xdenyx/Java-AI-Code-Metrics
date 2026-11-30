package com.research.tasktracker.dto;

import java.time.LocalDateTime;

public class ExportCommentDto {

    private String content;
    private String authorUsername;
    private String authorEmail;
    private LocalDateTime createdAt;

    public ExportCommentDto() {
    }

    public ExportCommentDto(String content, String authorUsername, String authorEmail, LocalDateTime createdAt) {
        this.content = content;
        this.authorUsername = authorUsername;
        this.authorEmail = authorEmail;
        this.createdAt = createdAt;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getAuthorUsername() {
        return authorUsername;
    }

    public void setAuthorUsername(String authorUsername) {
        this.authorUsername = authorUsername;
    }

    public String getAuthorEmail() {
        return authorEmail;
    }

    public void setAuthorEmail(String authorEmail) {
        this.authorEmail = authorEmail;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
