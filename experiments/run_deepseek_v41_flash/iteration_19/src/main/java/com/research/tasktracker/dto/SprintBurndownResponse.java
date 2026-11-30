package com.research.tasktracker.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class SprintBurndownResponse {

    private Long sprintId;
    private Long projectId;
    private LocalDate startDate;
    private LocalDate endDate;
    private int totalTasks;
    private List<BurndownPoint> points = new ArrayList<>();

    public SprintBurndownResponse() {
    }

    public Long getSprintId() {
        return sprintId;
    }

    public void setSprintId(Long sprintId) {
        this.sprintId = sprintId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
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

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public List<BurndownPoint> getPoints() {
        return points;
    }

    public void setPoints(List<BurndownPoint> points) {
        this.points = points == null ? new ArrayList<>() : points;
    }
}
