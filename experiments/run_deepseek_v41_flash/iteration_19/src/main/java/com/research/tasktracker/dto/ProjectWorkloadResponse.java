package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class ProjectWorkloadResponse {

    private Long projectId;
    private int totalTasks;
    private List<WorkloadEntry> entries = new ArrayList<>();

    public ProjectWorkloadResponse() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public List<WorkloadEntry> getEntries() {
        return entries;
    }

    public void setEntries(List<WorkloadEntry> entries) {
        this.entries = entries == null ? new ArrayList<>() : entries;
    }
}
