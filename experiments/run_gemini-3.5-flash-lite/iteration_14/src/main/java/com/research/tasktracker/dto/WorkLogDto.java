package com.research.tasktracker.dto;

import com.research.tasktracker.model.WorkLog;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class WorkLogDto {

    private Long id;
    private Long taskId;
    private String authorEmail;

    @NotNull(message = "Hours spent is required")
    @Min(value = 0, message = "Hours spent cannot be negative")
    private Double hoursSpent;

    private LocalDate workDate;
    private String description;
    private LocalDateTime createdAt;

    public WorkLogDto() {
    }

    public WorkLogDto(Long id, Long taskId, String authorEmail, Double hoursSpent, LocalDate workDate, String description, LocalDateTime createdAt) {
        this.id = id;
        this.taskId = taskId;
        this.authorEmail = authorEmail;
        this.hoursSpent = hoursSpent;
        this.workDate = workDate;
        this.description = description;
        this.createdAt = createdAt;
    }

    public static WorkLogDto fromEntity(WorkLog workLog) {
        Long tId = workLog.getTask() != null ? workLog.getTask().getId() : null;
        return new WorkLogDto(
                workLog.getId(),
                tId,
                workLog.getAuthorEmail(),
                workLog.getHoursSpent(),
                workLog.getWorkDate(),
                workLog.getDescription(),
                workLog.getCreatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getAuthorEmail() {
        return authorEmail;
    }

    public void setAuthorEmail(String authorEmail) {
        this.authorEmail = authorEmail;
    }

    public Double getHoursSpent() {
        return hoursSpent;
    }

    public void setHoursSpent(Double hoursSpent) {
        this.hoursSpent = hoursSpent;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
