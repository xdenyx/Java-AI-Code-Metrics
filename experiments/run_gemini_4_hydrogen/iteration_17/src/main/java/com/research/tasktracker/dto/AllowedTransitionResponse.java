package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskStatus;

public class AllowedTransitionResponse {

    private TaskStatus targetStatus;
    private boolean requiresResolutionComment;

    public AllowedTransitionResponse() {
    }

    public AllowedTransitionResponse(TaskStatus targetStatus, boolean requiresResolutionComment) {
        this.targetStatus = targetStatus;
        this.requiresResolutionComment = requiresResolutionComment;
    }

    public TaskStatus getTargetStatus() {
        return targetStatus;
    }

    public void setTargetStatus(TaskStatus targetStatus) {
        this.targetStatus = targetStatus;
    }

    public boolean isRequiresResolutionComment() {
        return requiresResolutionComment;
    }

    public void setRequiresResolutionComment(boolean requiresResolutionComment) {
        this.requiresResolutionComment = requiresResolutionComment;
    }
}