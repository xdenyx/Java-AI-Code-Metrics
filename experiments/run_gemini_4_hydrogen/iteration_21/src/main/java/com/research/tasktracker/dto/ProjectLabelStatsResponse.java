package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class ProjectLabelStatsResponse {

    private Long projectId;
    private String projectName;
    private int totalLabels;
    private int totalTasks;
    private int labeledTaskCount;
    private int unlabeledTaskCount;
    private List<LabelUsageStatsResponse> labelStats = new ArrayList<>();

    public ProjectLabelStatsResponse() {
    }

    public ProjectLabelStatsResponse(
            Long projectId,
            String projectName,
            int totalLabels,
            int totalTasks,
            int labeledTaskCount,
            int unlabeledTaskCount,
            List<LabelUsageStatsResponse> labelStats) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.totalLabels = totalLabels;
        this.totalTasks = totalTasks;
        this.labeledTaskCount = labeledTaskCount;
        this.unlabeledTaskCount = unlabeledTaskCount;
        this.labelStats = labelStats != null ? new ArrayList<>(labelStats) : new ArrayList<>();
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public int getTotalLabels() {
        return totalLabels;
    }

    public void setTotalLabels(int totalLabels) {
        this.totalLabels = totalLabels;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getLabeledTaskCount() {
        return labeledTaskCount;
    }

    public void setLabeledTaskCount(int labeledTaskCount) {
        this.labeledTaskCount = labeledTaskCount;
    }

    public int getUnlabeledTaskCount() {
        return unlabeledTaskCount;
    }

    public void setUnlabeledTaskCount(int unlabeledTaskCount) {
        this.unlabeledTaskCount = unlabeledTaskCount;
    }

    public List<LabelUsageStatsResponse> getLabelStats() {
        return labelStats;
    }

    public void setLabelStats(List<LabelUsageStatsResponse> labelStats) {
        this.labelStats = labelStats != null ? new ArrayList<>(labelStats) : new ArrayList<>();
    }
}
