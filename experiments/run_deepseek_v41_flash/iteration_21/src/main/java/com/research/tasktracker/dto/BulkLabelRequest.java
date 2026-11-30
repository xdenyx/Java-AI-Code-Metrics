package com.research.tasktracker.dto;

import com.research.tasktracker.model.BulkMode;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.ArrayList;
import java.util.List;

public class BulkLabelRequest {

    @NotEmpty(message = "taskIds must not be empty")
    private List<Long> taskIds = new ArrayList<>();

    @NotNull(message = "Label id is required")
    private Long labelId;

    private BulkMode mode;

    public BulkLabelRequest() {
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds == null ? new ArrayList<>() : taskIds;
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
