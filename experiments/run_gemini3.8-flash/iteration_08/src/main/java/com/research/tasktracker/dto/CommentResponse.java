package com.research.tasktracker.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class CommentResponse {

    private Long id;
    private Long taskId;
    private String content;
    private String authorUsername;
    private String authorEmail;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<String> mentionedUsernames = new ArrayList<String>();

    public CommentResponse() {
    }

    public CommentResponse(Long id, Long taskId, String content, String authorUsername, String authorEmail, LocalDateTime createdAt, LocalDateTime updatedAt, List<String> mentionedUsernames) {
        this.id = id;
        this.taskId = taskId;
        this.content = content;
        this.authorUsername = authorUsername;
        this.authorEmail = authorEmail;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        if (mentionedUsernames != null) {
            this.mentionedUsernames = mentionedUsernames;
        }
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

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getText() {
        return content;
    }

    public void setText(String text) {
        this.content = text;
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

    public String getAuthor() {
        return authorUsername != null ? authorUsername : authorEmail;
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

    public List<String> getMentionedUsernames() {
        return mentionedUsernames;
    }

    public void setMentionedUsernames(List<String> mentionedUsernames) {
        this.mentionedUsernames = mentionedUsernames;
    }

    public List<String> getMentions() {
        return mentionedUsernames;
    }

    public void setMentions(List<String> mentions) {
        this.mentionedUsernames = mentions;
    }
}
