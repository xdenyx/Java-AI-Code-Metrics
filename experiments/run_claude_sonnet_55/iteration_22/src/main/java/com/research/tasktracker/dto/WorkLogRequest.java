package com.research.tasktracker.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class WorkLogRequest {

    @NotNull(message = "hours must not be null")
    @DecimalMin(value = "0.01", message = "hours must be at least 0.01")
    @DecimalMax(value = "24", message = "hours must be at most 24")
    private Double hours;

    @NotNull(message = "workDate must not be null")
    private LocalDate workDate;

    @Size(max = 500, message = "description must be at most 500 characters")
    private String description;

    public WorkLogRequest() {
    }

    public Double getHours() {
        return hours;
    }

    public void setHours(Double hours) {
        this.hours = hours;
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
