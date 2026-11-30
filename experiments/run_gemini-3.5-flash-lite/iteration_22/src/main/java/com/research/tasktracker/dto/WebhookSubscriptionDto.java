package com.research.tasktracker.dto;

import com.research.tasktracker.model.WebhookSubscription;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDateTime;

public class WebhookSubscriptionDto {

    private Long id;
    private Long projectId;

    @NotBlank(message = "Webhook URL is required")
    @Pattern(regexp = "^https?://.*", message = "Invalid URL format")
    private String url;

    @NotBlank(message = "Webhook secret is required")
    private String secret;

    private boolean active;
    private LocalDateTime createdAt;

    public WebhookSubscriptionDto() {
        this.active = true;
    }

    public WebhookSubscriptionDto(Long id, Long projectId, String url, String secret, boolean active, LocalDateTime createdAt) {
        this.id = id;
        this.projectId = projectId;
        this.url = url;
        this.secret = secret;
        this.active = active;
        this.createdAt = createdAt;
    }

    public static WebhookSubscriptionDto fromEntity(WebhookSubscription sub) {
        Long pId = sub.getProject() != null ? sub.getProject().getId() : null;
        return new WebhookSubscriptionDto(
                sub.getId(),
                pId,
                sub.getUrl(),
                sub.getSecret(),
                sub.isActive(),
                sub.getCreatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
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

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
