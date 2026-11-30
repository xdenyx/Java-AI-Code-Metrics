package com.research.tasktracker.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ProjectSnapshotResponse {

    private String snapshotVersion = "1.0";
    private LocalDateTime exportedAt;

    @NotNull(message = "Project snapshot data is required")
    @Valid
    private ProjectSnapshotData project;

    @Valid
    private List<LabelSnapshotDto> labels = new ArrayList<>();

    @Valid
    private List<SprintSnapshotDto> sprints = new ArrayList<>();

    @Valid
    private List<TaskSnapshotDto> tasks = new ArrayList<>();

    public ProjectSnapshotResponse() {
    }

    public ProjectSnapshotResponse(
            String snapshotVersion,
            LocalDateTime exportedAt,
            ProjectSnapshotData project,
            List<LabelSnapshotDto> labels,
            List<SprintSnapshotDto> sprints,
            List<TaskSnapshotDto> tasks) {
        this.snapshotVersion = snapshotVersion != null ? snapshotVersion : "1.0";
        this.exportedAt = exportedAt;
        this.project = project;
        this.labels = labels != null ? new ArrayList<>(labels) : new ArrayList<>();
        this.sprints = sprints != null ? new ArrayList<>(sprints) : new ArrayList<>();
        this.tasks = tasks != null ? new ArrayList<>(tasks) : new ArrayList<>();
    }

    public String getSnapshotVersion() {
        return snapshotVersion;
    }

    public void setSnapshotVersion(String snapshotVersion) {
        this.snapshotVersion = snapshotVersion;
    }

    public LocalDateTime getExportedAt() {
        return exportedAt;
    }

    public void setExportedAt(LocalDateTime exportedAt) {
        this.exportedAt = exportedAt;
    }

    public ProjectSnapshotData getProject() {
        return project;
    }

    public void setProject(ProjectSnapshotData project) {
        this.project = project;
    }

    public List<LabelSnapshotDto> getLabels() {
        return labels;
    }

    public void setLabels(List<LabelSnapshotDto> labels) {
        this.labels = labels != null ? new ArrayList<>(labels) : new ArrayList<>();
    }

    public List<SprintSnapshotDto> getSprints() {
        return sprints;
    }

    public void setSprints(List<SprintSnapshotDto> sprints) {
        this.sprints = sprints != null ? new ArrayList<>(sprints) : new ArrayList<>();
    }

    public List<TaskSnapshotDto> getTasks() {
        return tasks;
    }

    public void setTasks(List<TaskSnapshotDto> tasks) {
        this.tasks = tasks != null ? new ArrayList<>(tasks) : new ArrayList<>();
    }
}
