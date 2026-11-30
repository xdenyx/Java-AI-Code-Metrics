package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotNull;

public class UpdateRecurringTemplateActiveRequest {

    @NotNull(message = "Active flag is required")
    private Boolean active;

    public UpdateRecurringTemplateActiveRequest() {
    }

    public UpdateRecurringTemplateActiveRequest(Boolean active) {
        this.active = active;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}