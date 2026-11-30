package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class ProjectImportResponse {

    private Long projectId;
    private String projectName;
    private ImportStrategy strategy;
    private int labelsImported;
    private int sprintsImported;
    private int tasksImported;
    private int commentsImported;
    private int tasksSkipped;
    private int tasksOverwritten;
    private int tasksCreated;
    private List<String> messages = new ArrayList<String>();

    public ProjectImportResponse() {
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

    public ImportStrategy getStrategy() {
        return strategy;
    }

    public void setStrategy(ImportStrategy strategy) {
        this.strategy = strategy;
    }

    public int getLabelsImported() {
        return labelsImported;
    }

    public void setLabelsImported(int labelsImported) {
        this.labelsImported = labelsImported;
    }

    public int getSprintsImported() {
        return sprintsImported;
    }

    public void setSprintsImported(int sprintsImported) {
        this.sprintsImported = sprintsImported;
    }

    public int getTasksImported() {
        return tasksImported;
    }

    public void setTasksImported(int tasksImported) {
        this.tasksImported = tasksImported;
    }

    public int getCommentsImported() {
        return commentsImported;
    }

    public void setCommentsImported(int commentsImported) {
        this.commentsImported = commentsImported;
    }

    public int getTasksSkipped() {
        return tasksSkipped;
    }

    public void setTasksSkipped(int tasksSkipped) {
        this.tasksSkipped = tasksSkipped;
    }

    public int getTasksOverwritten() {
        return tasksOverwritten;
    }

    public void setTasksOverwritten(int tasksOverwritten) {
        this.tasksOverwritten = tasksOverwritten;
    }

    public int getTasksCreated() {
        return tasksCreated;
    }

    public void setTasksCreated(int tasksCreated) {
        this.tasksCreated = tasksCreated;
    }

    public List<String> getMessages() {
        return messages;
    }

    public void setMessages(List<String> messages) {
        this.messages = messages != null ? messages : new ArrayList<String>();
    }
}
