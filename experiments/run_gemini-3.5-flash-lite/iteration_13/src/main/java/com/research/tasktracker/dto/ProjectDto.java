package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

public class ProjectDto {

    private Long id;

    @NotBlank(message = "Project name is required")
    private String name;

    private String description;
    private LocalDateTime createdAt;
    private List<TaskDto> tasks;
    private double totalEstimatedHours;
    private double totalLoggedHours;

    public ProjectDto() {
    }

    public ProjectDto(Long id, String name, String description, LocalDateTime createdAt, List<TaskDto> tasks, double totalEstimatedHours, double totalLoggedHours) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.createdAt = createdAt;
        this.tasks = tasks;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
    }

    public static ProjectDto fromEntity(com.research.tasktracker.model.Project project) {
        List<TaskDto> taskDtos = null;
        if (project.getTasks() != null) {
            taskDtos = project.getTasks().stream()
                    .map(TaskDto::fromEntity)
                    .collect(Collectors.toList());
        }
        return new ProjectDto(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getCreatedAt(),
                taskDtos,
                project.getTotalEstimatedHours(),
                project.getTotalLoggedHours()
        );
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<TaskDto> getTasks() {
        return tasks;
    }

    public void setTasks(List<TaskDto> tasks) {
        this.tasks = tasks;
    }

    public double getTotalEstimatedHours() {
        return totalEstimatedHours;
    }

    public void setTotalEstimatedHours(double totalEstimatedHours) {
        this.totalEstimatedHours = totalEstimatedHours;
    }

    public double getTotalLoggedHours() {
        return totalLoggedHours;
    }

    public void setTotalLoggedHours(double totalLoggedHours) {
        this.totalLoggedHours = totalLoggedHours;
    }
}
