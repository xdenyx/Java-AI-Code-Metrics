package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class TemplateRunResponse {

    private Long projectId;
    private int generated;
    private List<Long> taskIds = new ArrayList<>();

    public TemplateRunResponse() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public int getGenerated() {
        return generated;
    }

    public void setGenerated(int generated) {
        this.generated = generated;
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds;
    }
}
