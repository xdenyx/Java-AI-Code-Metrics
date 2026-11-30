package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class ProjectSnapshot {

    private ProjectData project;
    private List<LabelData> labels = new ArrayList<>();
    private List<SprintData> sprints = new ArrayList<>();
    private List<TaskData> tasks = new ArrayList<>();
    private List<CommentData> comments = new ArrayList<>();

    public ProjectSnapshot() {
    }

    public ProjectData getProject() {
        return project;
    }

    public void setProject(ProjectData project) {
        this.project = project;
    }

    public List<LabelData> getLabels() {
        return labels;
    }

    public void setLabels(List<LabelData> labels) {
        this.labels = labels == null ? new ArrayList<>() : labels;
    }

    public List<SprintData> getSprints() {
        return sprints;
    }

    public void setSprints(List<SprintData> sprints) {
        this.sprints = sprints == null ? new ArrayList<>() : sprints;
    }

    public List<TaskData> getTasks() {
        return tasks;
    }

    public void setTasks(List<TaskData> tasks) {
        this.tasks = tasks == null ? new ArrayList<>() : tasks;
    }

    public List<CommentData> getComments() {
        return comments;
    }

    public void setComments(List<CommentData> comments) {
        this.comments = comments == null ? new ArrayList<>() : comments;
    }
}
