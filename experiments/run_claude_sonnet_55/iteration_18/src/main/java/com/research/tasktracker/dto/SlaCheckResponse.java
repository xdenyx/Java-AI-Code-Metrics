package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class SlaCheckResponse {

    private Long projectId;
    private int checked;
    private int escalated;
    private List<Long> escalatedTaskIds = new ArrayList<>();

    public SlaCheckResponse() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public int getChecked() {
        return checked;
    }

    public void setChecked(int checked) {
        this.checked = checked;
    }

    public int getEscalated() {
        return escalated;
    }

    public void setEscalated(int escalated) {
        this.escalated = escalated;
    }

    public List<Long> getEscalatedTaskIds() {
        return escalatedTaskIds;
    }

    public void setEscalatedTaskIds(List<Long> escalatedTaskIds) {
        this.escalatedTaskIds = escalatedTaskIds;
    }
}
