package com.research.tasktracker.dto;

import com.research.tasktracker.model.SprintStatus;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class SprintBurndownResponse {

    private Long sprintId;
    private Long projectId;
    private String sprintName;
    private SprintStatus status;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDate referenceDate;
    private int totalTasks;
    private int completedTasks;
    private int remainingTasks;
    private double totalEstimatedHours;
    private double completedEstimatedHours;
    private double remainingEstimatedHours;
    private List<BurndownDataPointResponse> dataPoints = new ArrayList<>();

    public SprintBurndownResponse() {
    }

    public SprintBurndownResponse(
            Long sprintId,
            Long projectId,
            String sprintName,
            SprintStatus status,
            LocalDate startDate,
            LocalDate endDate,
            LocalDate referenceDate,
            int totalTasks,
            int completedTasks,
            int remainingTasks,
            double totalEstimatedHours,
            double completedEstimatedHours,
            double remainingEstimatedHours,
            List<BurndownDataPointResponse> dataPoints) {
        this.sprintId = sprintId;
        this.projectId = projectId;
        this.sprintName = sprintName;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
        this.referenceDate = referenceDate;
        this.totalTasks = totalTasks;
        this.completedTasks = completedTasks;
        this.remainingTasks = remainingTasks;
        this.totalEstimatedHours = totalEstimatedHours;
        this.completedEstimatedHours = completedEstimatedHours;
        this.remainingEstimatedHours = remainingEstimatedHours;
        this.dataPoints = dataPoints != null ? new ArrayList<>(dataPoints) : new ArrayList<>();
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

    public String getSprintName() {
        return sprintName;
    }

    public void setSprintName(String sprintName) {
        this.sprintName = sprintName;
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

    public LocalDate getReferenceDate() {
        return referenceDate;
    }

    public void setReferenceDate(LocalDate referenceDate) {
        this.referenceDate = referenceDate;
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

    public int getRemainingTasks() {
        return remainingTasks;
    }

    public void setRemainingTasks(int remainingTasks) {
        this.remainingTasks = remainingTasks;
    }

    public double getTotalEstimatedHours() {
        return totalEstimatedHours;
    }

    public void setTotalEstimatedHours(double totalEstimatedHours) {
        this.totalEstimatedHours = totalEstimatedHours;
    }

    public double getCompletedEstimatedHours() {
        return completedEstimatedHours;
    }

    public void setCompletedEstimatedHours(double completedEstimatedHours) {
        this.completedEstimatedHours = completedEstimatedHours;
    }

    public double getRemainingEstimatedHours() {
        return remainingEstimatedHours;
    }

    public void setRemainingEstimatedHours(double remainingEstimatedHours) {
        this.remainingEstimatedHours = remainingEstimatedHours;
    }

    public List<BurndownDataPointResponse> getDataPoints() {
        return dataPoints;
    }

    public void setDataPoints(List<BurndownDataPointResponse> dataPoints) {
        this.dataPoints = dataPoints != null ? new ArrayList<>(dataPoints) : new ArrayList<>();
    }
}