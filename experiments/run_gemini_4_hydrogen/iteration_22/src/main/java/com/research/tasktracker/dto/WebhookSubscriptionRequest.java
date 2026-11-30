package com.research.tasktracker.dto;

import com.research.tasktracker.model.WebhookEventType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashSet;
import java.util.Set;

public class WebhookSubscriptionRequest {

    @NotBlank(message = "Webhook URL is required")
    @Size(max = 1000, message = "Webhook URL must not exceed 1000 characters")
    private String url;

    @Size(max = 255, message = "Webhook secret must not exceed 255 characters")
    private String secret;

    @Size(max = 500, message = "Webhook description must not exceed 500 characters")
    private String description;

    @NotEmpty(message = "At least one webhook event type is required")
    private Set<WebhookEventType> events = new LinkedHashSet<>();

    private Boolean active;

    @Min(value = 0, message = "Max retries must be 0 or greater")
    @Max(value = 20, message = "Max retries must not exceed 20")
    private Integer maxRetries;

    @Min(value = 1, message = "Initial backoff seconds must be at least 1")
    @Max(value = 3600, message = "Initial backoff seconds must not exceed 3600")
    private Long initialBackoffSeconds;

    public WebhookSubscriptionRequest() {
    }

    public WebhookSubscriptionRequest(String url, String description, Set<WebhookEventType> events) {
        this(url, null, description, events, Boolean.TRUE, null, null);
    }

    public WebhookSubscriptionRequest(
            String url,
            String secret,
            String description,
            Set<WebhookEventType> events,
            Boolean active,
            Integer maxRetries,
            Long initialBackoffSeconds) {
        this.url = url;
        this.secret = secret;
        this.description = description;
        this.events = events != null ? new LinkedHashSet<>(events) : new LinkedHashSet<>();
        this.active = active;
        this.maxRetries = maxRetries;
        this.initialBackoffSeconds = initialBackoffSeconds;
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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Set<WebhookEventType> getEvents() {
        return events;
    }

    public void setEvents(Set<WebhookEventType> events) {
        this.events = events != null ? new LinkedHashSet<>(events) : new LinkedHashSet<>();
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public Integer getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(Integer maxRetries) {
        this.maxRetries = maxRetries;
    }

    public Long getInitialBackoffSeconds() {
        return initialBackoffSeconds;
    }

    public void setInitialBackoffSeconds(Long initialBackoffSeconds) {
        this.initialBackoffSeconds = initialBackoffSeconds;
    }
}