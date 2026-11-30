package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotNull;

public class TaskLabelRequest {

    @NotNull(message = "labelId must not be null")
    private Long labelId;

    public TaskLabelRequest() {
    }

    public Long getLabelId() {
        return labelId;
    }

    public void setLabelId(Long labelId) {
        this.labelId = labelId;
    }
}
