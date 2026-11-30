package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;

public class TaskLabelsRequest {

    @NotNull(message = "Label IDs list is required")
    private List<Long> labelIds = new ArrayList<>();

    public TaskLabelsRequest() {
    }

    public TaskLabelsRequest(List<Long> labelIds) {
        this.labelIds = labelIds != null ? new ArrayList<>(labelIds) : new ArrayList<>();
    }

    public List<Long> getLabelIds() {
        return labelIds;
    }

    public void setLabelIds(List<Long> labelIds) {
        this.labelIds = labelIds != null ? new ArrayList<>(labelIds) : new ArrayList<>();
    }
}
