package com.research.tasktracker.dto;

import com.research.tasktracker.model.SprintStatus;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class SprintBurndownResponse {

    private Long sprintId;
    private String sprintName;
    private SprintStatus status;
    private LocalDate startDate;
    private LocalDate endDate;
    private Double totalEstimatedHours;
    private int totalTasks;
    private List<BurndownDataPoint> dataPoints = new ArrayList<BurndownDataPoint>();

    public SprintBurndownResponse() {
    }

    public SprintBurndownResponse(Long sprintId, String sprintName, SprintStatus status, LocalDate startDate, LocalDate endDate, Double totalEstimatedHours, int totalTasks, List<BurndownDataPoint> dataPoints) {
        this.sprintId = sprintId;
        this.sprintName = sprintName;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalTasks = totalTasks;
        if (dataPoints != null) {
            this.dataPoints = dataPoints;
        }
    }

    public Long getSprintId() {
        return sprintId;
    }

    public void setSprintId(Long sprintId) {
        this.sprintId = sprintId;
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

    public Double getTotalEstimatedHours() {
        return totalEstimatedHours;
    }

    public void setTotalEstimatedHours(Double totalEstimatedHours) {
        this.totalEstimatedHours = totalEstimatedHours;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public List<BurndownDataPoint> getDataPoints() {
        return dataPoints;
    }

    public void setDataPoints(List<BurndownDataPoint> dataPoints) {
        this.dataPoints = dataPoints != null ? dataPoints : new ArrayList<BurndownDataPoint>();
    }
}
