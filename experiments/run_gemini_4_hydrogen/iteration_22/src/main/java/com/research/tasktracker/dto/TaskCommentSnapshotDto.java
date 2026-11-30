package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TaskCommentSnapshotDto {

    private Long originalId;

    @NotBlank(message = "Comment author email is required")
    @Size(max = 255, message = "Author email must not exceed 255 characters")
    private String authorEmail;

    @Size(max = 100, message = "Author name must not exceed 100 characters")
    private String authorName;

    @NotBlank(message = "Comment content is required")
    @Size(max = 2000, message = "Comment content must not exceed 2000 characters")
    private String content;

    private List<String> mentionedEmails = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public TaskCommentSnapshotDto() {
    }

    public TaskCommentSnapshotDto(
            Long originalId,
            String authorEmail,
            String authorName,
            String content,
            List<String> mentionedEmails,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this.originalId = originalId;
        this.authorEmail = authorEmail;
        this.authorName = authorName;
        this.content = content;
        this.mentionedEmails = mentionedEmails != null ? new ArrayList<>(mentionedEmails) : new ArrayList<>();
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public Long getOriginalId() {
        return originalId;
    }

    public void setOriginalId(Long originalId) {
        this.originalId = originalId;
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
}
