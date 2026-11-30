package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public class BulkLabelRequest {

    @NotEmpty(message = "taskIds must not be empty")
    @Size(max = 100, message = "taskIds must contain at most 100 ids")
    private List<Long> taskIds;

    @NotNull(message = "labelId must not be null")
    private Long labelId;

    private BulkMode mode;

    public BulkLabelRequest() {
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds;
    }

    public Long getLabelId() {
        return labelId;
    }

    public void setLabelId(Long labelId) {
        this.labelId = labelId;
    }

    public BulkMode getMode() {
        return mode;
    }

    public void setMode(BulkMode mode) {
        this.mode = mode;
    }
}
