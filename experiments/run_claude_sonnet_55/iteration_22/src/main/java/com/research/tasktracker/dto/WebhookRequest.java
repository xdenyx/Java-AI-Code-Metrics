package com.research.tasktracker.dto;

import com.research.tasktracker.model.WebhookEventType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

public class WebhookRequest {

    @NotBlank(message = "url must not be blank")
    @Size(max = 500, message = "url must be at most 500 characters")
    private String url;

    @NotEmpty(message = "events must not be empty")
    private List<WebhookEventType> events = new ArrayList<>();

    @Size(max = 128, message = "secret must be at most 128 characters")
    private String secret;

    private Boolean active;

    public WebhookRequest() {
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public List<WebhookEventType> getEvents() {
        return events;
    }

    public void setEvents(List<WebhookEventType> events) {
        this.events = events;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}
