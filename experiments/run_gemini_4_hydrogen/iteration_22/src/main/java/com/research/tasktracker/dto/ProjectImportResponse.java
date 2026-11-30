package com.research.tasktracker.dto;

import com.research.tasktracker.model.ConflictResolutionStrategy;
import java.time.LocalDateTime;

public class ProjectImportResponse {

    private Long projectId;
    private String projectName;
    private ConflictResolutionStrategy conflictStrategy;
    private String outcome;
    private boolean conflictDetected;
    private int importedLabelCount;
    private int importedSprintCount;
    private int importedTaskCount;
    private int importedCommentCount;
    private LocalDateTime importedAt;

    public ProjectImportResponse() {
    }

    public ProjectImportResponse(
            Long projectId,
            String projectName,
            ConflictResolutionStrategy conflictStrategy,
            String outcome,
            boolean conflictDetected,
            int importedLabelCount,
            int importedSprintCount,
            int importedTaskCount,
            int importedCommentCount,
            LocalDateTime importedAt) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.conflictStrategy = conflictStrategy;
        this.outcome = outcome;
        this.conflictDetected = conflictDetected;
        this.importedLabelCount = importedLabelCount;
        this.importedSprintCount = importedSprintCount;
        this.importedTaskCount = importedTaskCount;
        this.importedCommentCount = importedCommentCount;
        this.importedAt = importedAt;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public ConflictResolutionStrategy getConflictStrategy() {
        return conflictStrategy;
    }

    public void setConflictStrategy(ConflictResolutionStrategy conflictStrategy) {
        this.conflictStrategy = conflictStrategy;
    }

    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        this.outcome = outcome;
    }

    public boolean isConflictDetected() {
        return conflictDetected;
    }

    public void setConflictDetected(boolean conflictDetected) {
        this.conflictDetected = conflictDetected;
    }

    public int getImportedLabelCount() {
        return importedLabelCount;
    }

    public void setImportedLabelCount(int importedLabelCount) {
        this.importedLabelCount = importedLabelCount;
    }

    public int getImportedSprintCount() {
        return importedSprintCount;
    }

    public void setImportedSprintCount(int importedSprintCount) {
        this.importedSprintCount = importedSprintCount;
    }

    public int getImportedTaskCount() {
        return importedTaskCount;
    }

    public void setImportedTaskCount(int importedTaskCount) {
        this.importedTaskCount = importedTaskCount;
    }

    public int getImportedCommentCount() {
        return importedCommentCount;
    }

    public void setImportedCommentCount(int importedCommentCount) {
        this.importedCommentCount = importedCommentCount;
    }

    public LocalDateTime getImportedAt() {
        return importedAt;
    }

    public void setImportedAt(LocalDateTime importedAt) {
        this.importedAt = importedAt;
    }
}
