package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotNull;

public class UpdateWebhookActiveRequest {

    @NotNull(message = "Active flag is required")
    private Boolean active;

    public UpdateWebhookActiveRequest() {
    }

    public UpdateWebhookActiveRequest(Boolean active) {
        this.active = active;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}