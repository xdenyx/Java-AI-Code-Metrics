package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

public class WebhookSubscriptionRequest {

    @NotBlank(message = "Webhook URL is required")
    @Pattern(regexp = "^https?://.+", message = "Invalid webhook URL format. Must start with http:// or https://")
    @Size(max = 1000, message = "Webhook URL cannot exceed 1000 characters")
    @JsonAlias({"targetUrl", "endpointUrl"})
    private String url;

    @Size(max = 255, message = "Secret token cannot exceed 255 characters")
    @JsonAlias({"secretToken", "token"})
    private String secret;

    @JsonAlias({"subscribedEvents", "eventTypes"})
    private List<String> events = new ArrayList<String>();

    @JsonAlias({"enabled"})
    private Boolean active = true;

    @Size(max = 1000, message = "Description cannot exceed 1000 characters")
    private String description;

    public WebhookSubscriptionRequest() {
    }

    public WebhookSubscriptionRequest(String url) {
        this.url = url;
    }

    public WebhookSubscriptionRequest(String url, String secret, List<String> events) {
        this.url = url;
        this.secret = secret;
        if (events != null) {
            this.events = events;
        }
    }

    public WebhookSubscriptionRequest(String url, String secret, List<String> events, Boolean active, String description) {
        this.url = url;
        this.secret = secret;
        if (events != null) {
            this.events = events;
        }
        this.active = active != null ? active : true;
        this.description = description;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public List<String> getEvents() {
        return events;
    }

    public void setEvents(List<String> events) {
        this.events = events != null ? events : new ArrayList<String>();
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
