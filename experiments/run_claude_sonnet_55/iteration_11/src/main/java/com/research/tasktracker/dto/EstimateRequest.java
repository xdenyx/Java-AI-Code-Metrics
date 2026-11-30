package com.research.tasktracker.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public class EstimateRequest {

    @NotNull(message = "estimatedHours must not be null")
    @DecimalMin(value = "0.01", message = "estimatedHours must be at least 0.01")
    @DecimalMax(value = "10000", message = "estimatedHours must be at most 10000")
    private Double estimatedHours;

    public EstimateRequest() {
    }

    public Double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(Double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }
}
