package com.research.tasktracker.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ProjectExportResponse {

    private String version = "1.0";
    private LocalDateTime exportedAt;
    private Long projectId;
    private String name;
    private String description;
    private String ownerEmail;
    private LocalDateTime createdAt;
    private List<ExportLabelDto> labels = new ArrayList<ExportLabelDto>();
    private List<ExportSprintDto> sprints = new ArrayList<ExportSprintDto>();
    private List<ExportTaskDto> tasks = new ArrayList<ExportTaskDto>();

    public ProjectExportResponse() {
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public LocalDateTime getExportedAt() {
        return exportedAt;
    }

    public void setExportedAt(LocalDateTime exportedAt) {
        this.exportedAt = exportedAt;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getOwnerEmail() {
        return ownerEmail;
    }

    public void setOwnerEmail(String ownerEmail) {
        this.ownerEmail = ownerEmail;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<ExportLabelDto> getLabels() {
        return labels;
    }

    public void setLabels(List<ExportLabelDto> labels) {
        this.labels = labels != null ? labels : new ArrayList<ExportLabelDto>();
    }

    public List<ExportSprintDto> getSprints() {
        return sprints;
    }

    public void setSprints(List<ExportSprintDto> sprints) {
        this.sprints = sprints != null ? sprints : new ArrayList<ExportSprintDto>();
    }

    public List<ExportTaskDto> getTasks() {
        return tasks;
    }

    public void setTasks(List<ExportTaskDto> tasks) {
        this.tasks = tasks != null ? tasks : new ArrayList<ExportTaskDto>();
    }
}
