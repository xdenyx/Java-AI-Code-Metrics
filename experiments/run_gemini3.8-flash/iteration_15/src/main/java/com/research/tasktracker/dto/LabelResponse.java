package com.research.tasktracker.dto;

import java.time.LocalDateTime;

public class LabelResponse {

    private Long id;
    private Long projectId;
    private String name;
    private String color;
    private LocalDateTime createdAt;
    private int taskCount;

    public LabelResponse() {
    }

    public LabelResponse(Long id, Long projectId, String name, String color, LocalDateTime createdAt, int taskCount) {
        this.id = id;
        this.projectId = projectId;
        this.name = name;
        this.color = color;
        this.createdAt = createdAt;
        this.taskCount = taskCount;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public int getTaskCount() {
        return taskCount;
    }

    public void setTaskCount(int taskCount) {
        this.taskCount = taskCount;
    }
}
