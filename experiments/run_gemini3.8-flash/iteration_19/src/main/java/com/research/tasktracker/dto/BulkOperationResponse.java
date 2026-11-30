package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class BulkOperationResponse {

    private int totalItems;
    private int successCount;
    private int failureCount;
    private BulkOperationMode mode;
    private List<BulkItemResult> results = new ArrayList<BulkItemResult>();

    public BulkOperationResponse() {
    }

    public BulkOperationResponse(int totalItems, int successCount, int failureCount, BulkOperationMode mode, List<BulkItemResult> results) {
        this.totalItems = totalItems;
        this.successCount = successCount;
        this.failureCount = failureCount;
        this.mode = mode;
        if (results != null) {
            this.results = results;
        }
    }

    public int getTotalItems() {
        return totalItems;
    }

    public void setTotalItems(int totalItems) {
        this.totalItems = totalItems;
    }

    public int getTotalCount() {
        return totalItems;
    }

    public void setTotalCount(int totalCount) {
        this.totalItems = totalCount;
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

    public BulkOperationMode getMode() {
        return mode;
    }

    public void setMode(BulkOperationMode mode) {
        this.mode = mode;
    }

    public List<BulkItemResult> getResults() {
        return results;
    }

    public void setResults(List<BulkItemResult> results) {
        this.results = results != null ? results : new ArrayList<BulkItemResult>();
    }
}
