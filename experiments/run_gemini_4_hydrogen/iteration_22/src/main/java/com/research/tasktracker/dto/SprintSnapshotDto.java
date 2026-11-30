package com.research.tasktracker.dto;

import com.research.tasktracker.model.SprintStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class SprintSnapshotDto {

    private Long originalId;

    @NotBlank(message = "Sprint name is required")
    @Size(max = 150, message = "Sprint name must not exceed 150 characters")
    private String name;

    @Size(max = 1000, message = "Sprint goal must not exceed 1000 characters")
    private String goal;

    private SprintStatus status;

    @NotNull(message = "Sprint startDate is required")
    private LocalDate startDate;

    @NotNull(message = "Sprint endDate is required")
    private LocalDate endDate;

    private LocalDateTime createdAt;
    private LocalDateTime completedAt;

    public SprintSnapshotDto() {
    }

    public SprintSnapshotDto(
            Long originalId,
            String name,
            String goal,
            SprintStatus status,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime createdAt,
            LocalDateTime completedAt) {
        this.originalId = originalId;
        this.name = name;
        this.goal = goal;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
        this.createdAt = createdAt;
        this.completedAt = completedAt;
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

    public String getGoal() {
        return goal;
    }

    public void setGoal(String goal) {
        this.goal = goal;
    }

    public SprintStatus getStatus() {
        return status;
    }

    public void setStatus(SprintStatus status) {
        this.status = status;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
}
