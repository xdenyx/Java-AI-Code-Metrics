package com.research.tasktracker.dto;

import com.research.tasktracker.model.ConflictStrategy;
import jakarta.validation.constraints.NotNull;

public class ImportProjectRequest {

    @NotNull(message = "Snapshot is required")
    private ProjectSnapshot snapshot;

    private ConflictStrategy conflictStrategy;

    public ImportProjectRequest() {
    }

    public ProjectSnapshot getSnapshot() {
        return snapshot;
    }

    public void setSnapshot(ProjectSnapshot snapshot) {
        this.snapshot = snapshot;
    }

    public ConflictStrategy getConflictStrategy() {
        return conflictStrategy;
    }

    public void setConflictStrategy(ConflictStrategy conflictStrategy) {
        this.conflictStrategy = conflictStrategy;
    }
}
