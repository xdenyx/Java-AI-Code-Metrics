package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public class BulkLabelRequest {

    @NotEmpty(message = "Task IDs are required")
    private List<Long> taskIds;

    @NotNull(message = "Label ID is required")
    private Long labelId;

    private boolean bestEffort;

    public BulkLabelRequest() {
    }

    public BulkLabelRequest(List<Long> taskIds, Long labelId, boolean bestEffort) {
        this.taskIds = taskIds;
        this.labelId = labelId;
        this.bestEffort = bestEffort;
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

    public boolean isBestEffort() {
        return bestEffort;
    }

    public void setBestEffort(boolean bestEffort) {
        this.bestEffort = bestEffort;
    }
}
