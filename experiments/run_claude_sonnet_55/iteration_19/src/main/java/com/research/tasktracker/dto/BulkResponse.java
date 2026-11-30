package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class BulkResponse {

    private Long projectId;
    private String operation;
    private BulkMode mode;
    private int total;
    private int succeeded;
    private int failed;
    private boolean applied;
    private List<BulkItemResult> results = new ArrayList<>();

    public BulkResponse() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getOperation() {
        return operation;
    }

    public void setOperation(String operation) {
        this.operation = operation;
    }

    public BulkMode getMode() {
        return mode;
    }

    public void setMode(BulkMode mode) {
        this.mode = mode;
    }

    public int getTotal() {
        return total;
    }

    public void setTotal(int total) {
        this.total = total;
    }

    public int getSucceeded() {
        return succeeded;
    }

    public void setSucceeded(int succeeded) {
        this.succeeded = succeeded;
    }

    public int getFailed() {
        return failed;
    }

    public void setFailed(int failed) {
        this.failed = failed;
    }

    public boolean isApplied() {
        return applied;
    }

    public void setApplied(boolean applied) {
        this.applied = applied;
    }

    public List<BulkItemResult> getResults() {
        return results;
    }

    public void setResults(List<BulkItemResult> results) {
        this.results = results;
    }
}
