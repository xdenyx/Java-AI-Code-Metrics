package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public class BulkStatusUpdateRequest {

    @NotEmpty(message = "Task IDs are required")
    private List<Long> taskIds;

    @NotNull(message = "Target status is required")
    private TaskStatus targetStatus;

    private String resolutionComment;
    private boolean bestEffort;

    public BulkStatusUpdateRequest() {
    }

    public BulkStatusUpdateRequest(List<Long> taskIds, TaskStatus targetStatus, String resolutionComment, boolean bestEffort) {
        this.taskIds = taskIds;
        this.targetStatus = targetStatus;
        this.resolutionComment = resolutionComment;
        this.bestEffort = bestEffort;
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds;
    }

    public TaskStatus getTargetStatus() {
        return targetStatus;
    }

    public void setTargetStatus(TaskStatus targetStatus) {
        this.targetStatus = targetStatus;
    }

    public String getResolutionComment() {
        return resolutionComment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.resolutionComment = resolutionComment;
    }

    public boolean isBestEffort() {
        return bestEffort;
    }

    public void setBestEffort(boolean bestEffort) {
        this.bestEffort = bestEffort;
    }
}
