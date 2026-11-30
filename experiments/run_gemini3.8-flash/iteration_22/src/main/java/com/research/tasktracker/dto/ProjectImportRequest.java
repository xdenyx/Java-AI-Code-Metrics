package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public class ProjectImportRequest {

    private ImportStrategy strategy = ImportStrategy.SKIP;

    @JsonAlias({"snapshot", "project", "data"})
    private ProjectExportResponse snapshot;

    public ProjectImportRequest() {
    }

    public ProjectImportRequest(ProjectExportResponse snapshot, ImportStrategy strategy) {
        this.snapshot = snapshot;
        this.strategy = strategy != null ? strategy : ImportStrategy.SKIP;
    }

    public ImportStrategy getStrategy() {
        return strategy;
    }

    public void setStrategy(ImportStrategy strategy) {
        this.strategy = strategy;
    }

    public ProjectExportResponse getSnapshot() {
        return snapshot;
    }

    public void setSnapshot(ProjectExportResponse snapshot) {
        this.snapshot = snapshot;
    }
}
