package com.research.tasktracker.event;

import java.time.LocalDateTime;

public class TaskCommentMentionEvent {

    private final Long taskId;
    private final String taskTitle;
    private final Long commentId;
    private final String authorUsername;
    private final String mentionedUsername;
    private final String recipientEmail;
    private final String commentContent;
    private final LocalDateTime timestamp;

    public TaskCommentMentionEvent(Long taskId, String taskTitle, Long commentId, String authorUsername, String mentionedUsername, String recipientEmail, String commentContent, LocalDateTime timestamp) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.commentId = commentId;
        this.authorUsername = authorUsername;
        this.mentionedUsername = mentionedUsername;
        this.recipientEmail = recipientEmail;
        this.commentContent = commentContent;
        this.timestamp = timestamp;
    }

    public Long getTaskId() {
        return taskId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public Long getCommentId() {
        return commentId;
    }

    public String getAuthorUsername() {
        return authorUsername;
    }

    public String getMentionedUsername() {
        return mentionedUsername;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public String getCommentContent() {
        return commentContent;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
