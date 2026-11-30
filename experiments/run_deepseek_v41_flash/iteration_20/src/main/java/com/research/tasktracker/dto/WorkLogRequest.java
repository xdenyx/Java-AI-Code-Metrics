package com.research.tasktracker.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class WorkLogRequest {

    @NotNull(message = "Logged date is required")
    private LocalDate loggedDate;

    @NotNull(message = "Hours are required")
    @DecimalMin(value = "0.01", message = "Hours must be greater than zero")
    @DecimalMax(value = "24.0", message = "Hours must not exceed 24 per log entry")
    private Double hours;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    public WorkLogRequest() {
    }

    public WorkLogRequest(LocalDate loggedDate, Double hours, String description) {
        this.loggedDate = loggedDate;
        this.hours = hours;
        this.description = description;
    }

    public LocalDate getLoggedDate() {
        return loggedDate;
    }

    public void setLoggedDate(LocalDate loggedDate) {
        this.loggedDate = loggedDate;
    }

    public Double getHours() {
        return hours;
    }

    public void setHours(Double hours) {
        this.hours = hours;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
