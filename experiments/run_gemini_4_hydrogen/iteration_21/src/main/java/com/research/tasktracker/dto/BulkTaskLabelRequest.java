package com.research.tasktracker.dto;

import com.research.tasktracker.model.BulkExecutionMode;
import com.research.tasktracker.model.BulkLabelAction;
import jakarta.validation.constraints.NotEmpty;
import java.util.ArrayList;
import java.util.List;

public class BulkTaskLabelRequest {

    @NotEmpty(message = "Task IDs list is required")
    private List<Long> taskIds = new ArrayList<>();

    @NotEmpty(message = "Label IDs list is required")
    private List<Long> labelIds = new ArrayList<>();

    private BulkLabelAction action;

    private BulkExecutionMode mode;

    public BulkTaskLabelRequest() {
    }

    public BulkTaskLabelRequest(List<Long> taskIds, List<Long> labelIds, BulkLabelAction action, BulkExecutionMode mode) {
        this.taskIds = taskIds != null ? new ArrayList<>(taskIds) : new ArrayList<>();
        this.labelIds = labelIds != null ? new ArrayList<>(labelIds) : new ArrayList<>();
        this.action = action;
        this.mode = mode;
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds != null ? new ArrayList<>(taskIds) : new ArrayList<>();
    }

    public List<Long> getLabelIds() {
        return labelIds;
    }

    public void setLabelIds(List<Long> labelIds) {
        this.labelIds = labelIds != null ? new ArrayList<>(labelIds) : new ArrayList<>();
    }

    public BulkLabelAction getAction() {
        return action;
    }

    public void setAction(BulkLabelAction action) {
        this.action = action;
    }

    public BulkExecutionMode getMode() {
        return mode;
    }

    public void setMode(BulkExecutionMode mode) {
        this.mode = mode;
    }
}
