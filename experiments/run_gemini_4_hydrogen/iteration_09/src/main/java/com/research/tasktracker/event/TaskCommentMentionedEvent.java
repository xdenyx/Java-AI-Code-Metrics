package com.research.tasktracker.event;

import java.time.LocalDateTime;
import org.springframework.context.ApplicationEvent;

public class TaskCommentMentionedEvent extends ApplicationEvent {

    private final Long taskId;
    private final Long projectId;
    private final String taskTitle;
    private final Long commentId;
    private final String authorEmail;
    private final String mentionedUserEmail;
    private final String commentContent;
    private final LocalDateTime occurredAt;

    public TaskCommentMentionedEvent(
            Object source,
            Long taskId,
            Long projectId,
            String taskTitle,
            Long commentId,
            String authorEmail,
            String mentionedUserEmail,
            String commentContent,
            LocalDateTime occurredAt) {
        super(source);
        this.taskId = taskId;
        this.projectId = projectId;
        this.taskTitle = taskTitle;
        this.commentId = commentId;
        this.authorEmail = authorEmail;
        this.mentionedUserEmail = mentionedUserEmail;
        this.commentContent = commentContent;
        this.occurredAt = occurredAt != null ? occurredAt : LocalDateTime.now();
    }

    public Long getTaskId() {
        return taskId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public Long getCommentId() {
        return commentId;
    }

    public String getAuthorEmail() {
        return authorEmail;
    }

    public String getMentionedUserEmail() {
        return mentionedUserEmail;
    }

    public String getCommentContent() {
        return commentContent;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }
}
