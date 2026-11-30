package com.research.tasktracker.dto;

import com.research.tasktracker.model.ConflictStrategy;

public class ImportResult {

    private Long projectId;
    private String projectName;
    private ConflictStrategy strategy;
    private boolean projectCreated;
    private int labelsCreated;
    private int labelsSkipped;
    private int labelsUpdated;
    private int sprintsCreated;
    private int sprintsSkipped;
    private int sprintsUpdated;
    private int tasksCreated;
    private int tasksSkipped;
    private int tasksUpdated;
    private int commentsCreated;
    private int commentsSkipped;
    private int commentsUpdated;
    private int blockersLinked;

    public ImportResult() {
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

    public ConflictStrategy getStrategy() {
        return strategy;
    }

    public void setStrategy(ConflictStrategy strategy) {
        this.strategy = strategy;
    }

    public boolean isProjectCreated() {
        return projectCreated;
    }

    public void setProjectCreated(boolean projectCreated) {
        this.projectCreated = projectCreated;
    }

    public int getLabelsCreated() {
        return labelsCreated;
    }

    public void setLabelsCreated(int labelsCreated) {
        this.labelsCreated = labelsCreated;
    }

    public int getLabelsSkipped() {
        return labelsSkipped;
    }

    public void setLabelsSkipped(int labelsSkipped) {
        this.labelsSkipped = labelsSkipped;
    }

    public int getLabelsUpdated() {
        return labelsUpdated;
    }

    public void setLabelsUpdated(int labelsUpdated) {
        this.labelsUpdated = labelsUpdated;
    }

    public int getSprintsCreated() {
        return sprintsCreated;
    }

    public void setSprintsCreated(int sprintsCreated) {
        this.sprintsCreated = sprintsCreated;
    }

    public int getSprintsSkipped() {
        return sprintsSkipped;
    }

    public void setSprintsSkipped(int sprintsSkipped) {
        this.sprintsSkipped = sprintsSkipped;
    }

    public int getSprintsUpdated() {
        return sprintsUpdated;
    }

    public void setSprintsUpdated(int sprintsUpdated) {
        this.sprintsUpdated = sprintsUpdated;
    }

    public int getTasksCreated() {
        return tasksCreated;
    }

    public void setTasksCreated(int tasksCreated) {
        this.tasksCreated = tasksCreated;
    }

    public int getTasksSkipped() {
        return tasksSkipped;
    }

    public void setTasksSkipped(int tasksSkipped) {
        this.tasksSkipped = tasksSkipped;
    }

    public int getTasksUpdated() {
        return tasksUpdated;
    }

    public void setTasksUpdated(int tasksUpdated) {
        this.tasksUpdated = tasksUpdated;
    }

    public int getCommentsCreated() {
        return commentsCreated;
    }

    public void setCommentsCreated(int commentsCreated) {
        this.commentsCreated = commentsCreated;
    }

    public int getCommentsSkipped() {
        return commentsSkipped;
    }

    public void setCommentsSkipped(int commentsSkipped) {
        this.commentsSkipped = commentsSkipped;
    }

    public int getCommentsUpdated() {
        return commentsUpdated;
    }

    public void setCommentsUpdated(int commentsUpdated) {
        this.commentsUpdated = commentsUpdated;
    }

    public int getBlockersLinked() {
        return blockersLinked;
    }

    public void setBlockersLinked(int blockersLinked) {
        this.blockersLinked = blockersLinked;
    }
}
