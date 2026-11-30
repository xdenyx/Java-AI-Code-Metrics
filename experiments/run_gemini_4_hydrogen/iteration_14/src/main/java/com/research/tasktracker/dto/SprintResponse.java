package com.research.tasktracker.dto;

import com.research.tasktracker.model.SprintStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SprintResponse {

    private Long id;
    private Long projectId;
    private String name;
    private String goal;
    private SprintStatus status;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private int totalTasks;
    private int completedTasks;
    private List<Long> taskIds = new ArrayList<>();
    private List<Long> movedToBacklogTaskIds = new ArrayList<>();

    public SprintResponse() {
    }

    public SprintResponse(
            Long id,
            Long projectId,
            String name,
            String goal,
            SprintStatus status,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime createdAt,
            LocalDateTime completedAt,
            int totalTasks,
            int completedTasks,
            List<Long> taskIds,
            List<Long> movedToBacklogTaskIds) {
        this.id = id;
        this.projectId = projectId;
        this.name = name;
        this.goal = goal;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
        this.createdAt = createdAt;
        this.completedAt = completedAt;
        this.totalTasks = totalTasks;
        this.completedTasks = completedTasks;
        this.taskIds = taskIds != null ? new ArrayList<>(taskIds) : new ArrayList<>();
        this.movedToBacklogTaskIds = movedToBacklogTaskIds != null ? new ArrayList<>(movedToBacklogTaskIds) : new ArrayList<>();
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

    public String getGoal() {
        return goal;
    }

    public void setGoal(String goal) {
        this.goal = goal;
    }

    public SprintStatus getStatus() {
        return status;
    }

    public void setStatus(SprintStatus status) {
        this.status = status;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getCompletedTasks() {
        return completedTasks;
    }

    public void setCompletedTasks(int completedTasks) {
        this.completedTasks = completedTasks;
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds != null ? new ArrayList<>(taskIds) : new ArrayList<>();
    }

    public List<Long> getMovedToBacklogTaskIds() {
        return movedToBacklogTaskIds;
    }

    public void setMovedToBacklogTaskIds(List<Long> movedToBacklogTaskIds) {
        this.movedToBacklogTaskIds = movedToBacklogTaskIds != null ? new ArrayList<>(movedToBacklogTaskIds) : new ArrayList<>();
    }
}