package com.research.tasktracker.dto;

import com.research.tasktracker.model.BulkMode;

import java.util.ArrayList;
import java.util.List;

public class BulkOperationResponse {

    private BulkMode mode;
    private int totalItems;
    private int successCount;
    private int failureCount;
    private List<BulkItemResult> results = new ArrayList<>();

    public BulkOperationResponse() {
    }

    public BulkMode getMode() {
        return mode;
    }

    public void setMode(BulkMode mode) {
        this.mode = mode;
    }

    public int getTotalItems() {
        return totalItems;
    }

    public void setTotalItems(int totalItems) {
        this.totalItems = totalItems;
    }

    public int getSuccessCount() {
        return successCount;
    }

    public void setSuccessCount(int successCount) {
        this.successCount = successCount;
    }

    public int getFailureCount() {
        return failureCount;
    }

    public void setFailureCount(int failureCount) {
        this.failureCount = failureCount;
    }

    public List<BulkItemResult> getResults() {
        return results;
    }

    public void setResults(List<BulkItemResult> results) {
        this.results = results == null ? new ArrayList<>() : results;
    }
}
