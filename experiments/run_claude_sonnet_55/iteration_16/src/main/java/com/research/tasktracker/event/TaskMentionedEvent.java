package com.research.tasktracker.event;

public class TaskMentionedEvent {

    private final Long taskId;
    private final Long commentId;
    private final String taskTitle;
    private final String mentionedUsername;
    private final String author;

    public TaskMentionedEvent(Long taskId, Long commentId, String taskTitle,
                              String mentionedUsername, String author) {
        this.taskId = taskId;
        this.commentId = commentId;
        this.taskTitle = taskTitle;
        this.mentionedUsername = mentionedUsername;
        this.author = author;
    }

    public Long getTaskId() {
        return taskId;
    }

    public Long getCommentId() {
        return commentId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public String getMentionedUsername() {
        return mentionedUsername;
    }

    public String getAuthor() {
        return author;
    }
}
