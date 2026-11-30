package com.research.tasktracker.event;

import java.time.LocalDateTime;

public class TaskCommentAddedEvent {

    private final Long commentId;
    private final Long taskId;
    private final Long projectId;
    private final String authorUsername;
    private final String content;
    private final LocalDateTime timestamp;

    public TaskCommentAddedEvent(Long commentId, Long taskId, Long projectId, String authorUsername, String content, LocalDateTime timestamp) {
        this.commentId = commentId;
        this.taskId = taskId;
        this.projectId = projectId;
        this.authorUsername = authorUsername;
        this.content = content;
        this.timestamp = timestamp;
    }

    public Long getCommentId() {
        return commentId;
    }

    public Long getTaskId() {
        return taskId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getAuthorUsername() {
        return authorUsername;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
