package com.research.tasktracker.event;

import com.research.tasktracker.model.TaskComment;

public class TaskCommentMentionEvent {

    private final TaskComment comment;
    private final String mentionedEmail;

    public TaskCommentMentionEvent(TaskComment comment, String mentionedEmail) {
        this.comment = comment;
        this.mentionedEmail = mentionedEmail;
    }

    public TaskComment getComment() {
        return comment;
    }

    public String getMentionedEmail() {
        return mentionedEmail;
    }
}
