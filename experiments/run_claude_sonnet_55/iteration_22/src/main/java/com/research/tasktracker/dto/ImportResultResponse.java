package com.research.tasktracker.dto;

public class ImportResultResponse {

    private ImportStrategy strategy;
    private String outcome;
    private Long projectId;
    private String projectName;
    private int tasks;
    private int sprints;
    private int labels;
    private int comments;

    public ImportResultResponse() {
    }

    public ImportStrategy getStrategy() {
        return strategy;
    }

    public void setStrategy(ImportStrategy strategy) {
        this.strategy = strategy;
    }

    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        this.outcome = outcome;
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

    public int getTasks() {
        return tasks;
    }

    public void setTasks(int tasks) {
        this.tasks = tasks;
    }

    public int getSprints() {
        return sprints;
    }

    public void setSprints(int sprints) {
        this.sprints = sprints;
    }

    public int getLabels() {
        return labels;
    }

    public void setLabels(int labels) {
        this.labels = labels;
    }

    public int getComments() {
        return comments;
    }

    public void setComments(int comments) {
        this.comments = comments;
    }
}
