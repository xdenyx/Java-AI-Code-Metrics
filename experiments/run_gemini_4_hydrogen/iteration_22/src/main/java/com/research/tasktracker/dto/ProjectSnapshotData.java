package com.research.tasktracker.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public class ProjectSnapshotData {

    private Long originalId;

    @NotBlank(message = "Project name is required")
    @Size(max = 150, message = "Project name must not exceed 150 characters")
    private String name;

    @Size(max = 1000, message = "Project description must not exceed 1000 characters")
    private String description;

    @Email(message = "Owner email must be a valid email address")
    @Size(max = 255, message = "Owner email must not exceed 255 characters")
    private String ownerEmail;

    private boolean archived;
    private LocalDateTime archivedAt;
    private LocalDateTime createdAt;

    public ProjectSnapshotData() {
    }

    public ProjectSnapshotData(
            Long originalId,
            String name,
            String description,
            String ownerEmail,
            boolean archived,
            LocalDateTime archivedAt,
            LocalDateTime createdAt) {
        this.originalId = originalId;
        this.name = name;
        this.description = description;
        this.ownerEmail = ownerEmail;
        this.archived = archived;
        this.archivedAt = archivedAt;
        this.createdAt = createdAt;
    }

    public Long getOriginalId() {
        return originalId;
    }

    public void setOriginalId(Long originalId) {
        this.originalId = originalId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getOwnerEmail() {
        return ownerEmail;
    }

    public void setOwnerEmail(String ownerEmail) {
        this.ownerEmail = ownerEmail;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    public LocalDateTime getArchivedAt() {
        return archivedAt;
    }

    public void setArchivedAt(LocalDateTime archivedAt) {
        this.archivedAt = archivedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
