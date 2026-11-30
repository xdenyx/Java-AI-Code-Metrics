package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public class WorkLogRequest {

    @NotNull(message = "Hours spent is required")
    @DecimalMin(value = "0.01", inclusive = true, message = "Hours spent must be greater than zero")
    @DecimalMax(value = "24.0", inclusive = true, message = "Hours spent cannot exceed 24 hours per log")
    @JsonAlias({"hours", "timeSpent", "timeSpentHours"})
    private Double hoursSpent;

    @NotNull(message = "Work date is required")
    @JsonAlias({"date"})
    private LocalDate workDate;

    @Size(max = 1000, message = "Description cannot exceed 1000 characters")
    private String description;

    public WorkLogRequest() {
    }

    public WorkLogRequest(Double hoursSpent, LocalDate workDate, String description) {
        this.hoursSpent = hoursSpent;
        this.workDate = workDate;
        this.description = description;
    }

    public Double getHoursSpent() {
        return hoursSpent;
    }

    public void setHoursSpent(Double hoursSpent) {
        this.hoursSpent = hoursSpent;
    }

    public Double getHours() {
        return hoursSpent;
    }

    public void setHours(Double hours) {
        this.hoursSpent = hours;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public LocalDate getDate() {
        return workDate;
    }

    public void setDate(LocalDate date) {
        this.workDate = date;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
