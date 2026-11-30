package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotEmpty;
import java.util.ArrayList;
import java.util.List;

public class BulkTaskRequest {

    @NotEmpty(message = "Task IDs list cannot be empty")
    @JsonAlias({"ids", "tasks"})
    private List<Long> taskIds = new ArrayList<Long>();

    private TaskStatus status;

    @JsonAlias({"resolutionComment", "reason"})
    private String comment;

    @JsonAlias({"email", "assignee"})
    private String assigneeEmail;

    private List<Long> labelIds = new ArrayList<Long>();

    @JsonAlias({"labels", "tags"})
    private List<String> labelNames = new ArrayList<String>();

    private String labelAction = "ADD";

    private BulkOperationMode mode = BulkOperationMode.BEST_EFFORT;

    public BulkTaskRequest() {
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds != null ? taskIds : new ArrayList<Long>();
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public List<Long> getLabelIds() {
        return labelIds;
    }

    public void setLabelIds(List<Long> labelIds) {
        this.labelIds = labelIds != null ? labelIds : new ArrayList<Long>();
    }

    public List<String> getLabelNames() {
        return labelNames;
    }

    public void setLabelNames(List<String> labelNames) {
        this.labelNames = labelNames != null ? labelNames : new ArrayList<String>();
    }

    public String getLabelAction() {
        return labelAction;
    }

    public void setLabelAction(String labelAction) {
        this.labelAction = labelAction;
    }

    public BulkOperationMode getMode() {
        return mode;
    }

    public void setMode(BulkOperationMode mode) {
        this.mode = mode;
    }
}
