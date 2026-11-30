package com.research.tasktracker.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ProjectResponse {

    private Long id;
    private String name;
    private String description;
    private String ownerEmail;
    private LocalDateTime createdAt;
    private List<TaskResponse> tasks = new ArrayList<>();

    public ProjectResponse() {
    }

    public ProjectResponse(Long id, String name, String description, LocalDateTime createdAt, List<TaskResponse> tasks) {
        this(id, name, description, null, createdAt, tasks);
    }

    public ProjectResponse(Long id, String name, String description, String ownerEmail, LocalDateTime createdAt, List<TaskResponse> tasks) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.ownerEmail = ownerEmail;
        this.createdAt = createdAt;
        this.tasks = tasks != null ? tasks : new ArrayList<>();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public List<TaskResponse> getTasks() {
        return tasks;
    }

    public void setTasks(List<TaskResponse> tasks) {
        this.tasks = tasks != null ? tasks : new ArrayList<>();
    }
}
