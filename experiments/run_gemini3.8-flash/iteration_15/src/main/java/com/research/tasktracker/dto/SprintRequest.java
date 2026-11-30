package com.research.tasktracker.dto;

import com.research.tasktracker.model.SprintStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public class SprintRequest {

    @NotBlank(message = "Sprint name is required")
    @Size(max = 255, message = "Sprint name cannot exceed 255 characters")
    private String name;

    @Size(max = 1000, message = "Sprint goal cannot exceed 1000 characters")
    private String goal;

    private SprintStatus status;

    private LocalDate startDate;

    private LocalDate endDate;

    public SprintRequest() {
    }

    public SprintRequest(String name, String goal, LocalDate startDate, LocalDate endDate) {
        this.name = name;
        this.goal = goal;
        this.startDate = startDate;
        this.endDate = endDate;
        this.status = SprintStatus.PLANNED;
    }

    public SprintRequest(String name, String goal, SprintStatus status, LocalDate startDate, LocalDate endDate) {
        this.name = name;
        this.goal = goal;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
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
}
