package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotEmpty;
import java.util.ArrayList;
import java.util.List;

public class BulkLabelRequest {

    @NotEmpty(message = "Task IDs list cannot be empty")
    @JsonAlias({"ids", "tasks"})
    private List<Long> taskIds = new ArrayList<Long>();

    private List<Long> labelIds = new ArrayList<Long>();

    @JsonAlias({"labels", "tags"})
    private List<String> labelNames = new ArrayList<String>();

    private String action = "ADD";

    private BulkOperationMode mode = BulkOperationMode.BEST_EFFORT;

    public BulkLabelRequest() {
    }

    public BulkLabelRequest(List<Long> taskIds, List<Long> labelIds) {
        this.taskIds = taskIds;
        this.labelIds = labelIds;
        this.action = "ADD";
        this.mode = BulkOperationMode.BEST_EFFORT;
    }

    public BulkLabelRequest(List<Long> taskIds, List<Long> labelIds, String action, BulkOperationMode mode) {
        this.taskIds = taskIds;
        this.labelIds = labelIds;
        this.action = action != null ? action : "ADD";
        this.mode = mode;
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds != null ? taskIds : new ArrayList<Long>();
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

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public BulkOperationMode getMode() {
        return mode;
    }

    public void setMode(BulkOperationMode mode) {
        this.mode = mode;
    }
}
