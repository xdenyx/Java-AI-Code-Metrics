package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public class WorkLogRequest {

    @NotNull(message = "Spent hours is required")
    @Positive(message = "Spent hours must be greater than 0")
    private Double spentHours;

    @NotNull(message = "Work date is required")
    private LocalDate workDate;

    @NotBlank(message = "Work log description is required")
    @Size(max = 1000, message = "Work log description must not exceed 1000 characters")
    private String description;

    public WorkLogRequest() {
    }

    public WorkLogRequest(Double spentHours, LocalDate workDate, String description) {
        this.spentHours = spentHours;
        this.workDate = workDate;
        this.description = description;
    }

    public Double getSpentHours() {
        return spentHours;
    }

    public void setSpentHours(Double spentHours) {
        this.spentHours = spentHours;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
