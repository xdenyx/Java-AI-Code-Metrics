package com.research.tasktracker.dto;

import com.research.tasktracker.model.ConflictResolutionStrategy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public class ProjectImportRequest {

    @NotNull(message = "Snapshot is required")
    @Valid
    private ProjectSnapshotResponse snapshot;

    private ConflictResolutionStrategy conflictStrategy;

    public ProjectImportRequest() {
    }

    public ProjectImportRequest(ProjectSnapshotResponse snapshot, ConflictResolutionStrategy conflictStrategy) {
        this.snapshot = snapshot;
        this.conflictStrategy = conflictStrategy;
    }

    public ProjectSnapshotResponse getSnapshot() {
        return snapshot;
    }

    public void setSnapshot(ProjectSnapshotResponse snapshot) {
        this.snapshot = snapshot;
    }

    public ConflictResolutionStrategy getConflictStrategy() {
        return conflictStrategy;
    }

    public void setConflictStrategy(ConflictResolutionStrategy conflictStrategy) {
        this.conflictStrategy = conflictStrategy;
    }
}
