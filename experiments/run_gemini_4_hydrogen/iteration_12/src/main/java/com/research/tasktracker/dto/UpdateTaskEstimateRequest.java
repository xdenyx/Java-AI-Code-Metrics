package com.research.tasktracker.dto;

import jakarta.validation.constraints.Positive;

public class UpdateTaskEstimateRequest {

    @Positive(message = "Estimated hours must be greater than 0")
    private Double estimatedHours;

    public UpdateTaskEstimateRequest() {
    }

    public UpdateTaskEstimateRequest(Double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public Double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(Double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }
}
