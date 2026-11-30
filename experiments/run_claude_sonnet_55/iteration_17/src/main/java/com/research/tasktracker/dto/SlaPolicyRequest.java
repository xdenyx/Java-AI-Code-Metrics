package com.research.tasktracker.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class SlaPolicyRequest {

    @NotNull(message = "startWithinMinutes must not be null")
    @Min(value = 1, message = "startWithinMinutes must be at least 1")
    private Integer startWithinMinutes;

    @NotNull(message = "resolveWithinMinutes must not be null")
    @Min(value = 1, message = "resolveWithinMinutes must be at least 1")
    private Integer resolveWithinMinutes;

    public SlaPolicyRequest() {
    }

    public Integer getStartWithinMinutes() {
        return startWithinMinutes;
    }

    public void setStartWithinMinutes(Integer startWithinMinutes) {
        this.startWithinMinutes = startWithinMinutes;
    }

    public Integer getResolveWithinMinutes() {
        return resolveWithinMinutes;
    }

    public void setResolveWithinMinutes(Integer resolveWithinMinutes) {
        this.resolveWithinMinutes = resolveWithinMinutes;
    }
}
