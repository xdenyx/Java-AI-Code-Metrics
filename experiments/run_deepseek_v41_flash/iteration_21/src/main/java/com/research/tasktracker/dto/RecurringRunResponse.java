package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class RecurringRunResponse {

    private Long projectId;
    private int triggeredCount;
    private List<Long> createdTaskIds = new ArrayList<>();

    public RecurringRunResponse() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public int getTriggeredCount() {
        return triggeredCount;
    }

    public void setTriggeredCount(int triggeredCount) {
        this.triggeredCount = triggeredCount;
    }

    public List<Long> getCreatedTaskIds() {
        return createdTaskIds;
    }

    public void setCreatedTaskIds(List<Long> createdTaskIds) {
        this.createdTaskIds = createdTaskIds == null ? new ArrayList<>() : createdTaskIds;
    }
}
