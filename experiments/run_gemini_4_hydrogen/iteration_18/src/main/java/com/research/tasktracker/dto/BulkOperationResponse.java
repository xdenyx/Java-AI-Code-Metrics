package com.research.tasktracker.dto;

import com.research.tasktracker.model.BulkExecutionMode;
import com.research.tasktracker.model.BulkOperationType;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class BulkOperationResponse {

    private BulkOperationType operationType;
    private BulkExecutionMode mode;
    private boolean rolledBack;
    private int totalRequested;
    private int succeededCount;
    private int failedCount;
    private int rolledBackCount;
    private LocalDateTime processedAt;
    private List<BulkTaskItemResult> results = new ArrayList<>();

    public BulkOperationResponse() {
    }

    public BulkOperationResponse(
            BulkOperationType operationType,
            BulkExecutionMode mode,
            boolean rolledBack,
            int totalRequested,
            int succeededCount,
            int failedCount,
            int rolledBackCount,
            LocalDateTime processedAt,
            List<BulkTaskItemResult> results) {
        this.operationType = operationType;
        this.mode = mode;
        this.rolledBack = rolledBack;
        this.totalRequested = totalRequested;
        this.succeededCount = succeededCount;
        this.failedCount = failedCount;
        this.rolledBackCount = rolledBackCount;
        this.processedAt = processedAt;
        this.results = results != null ? new ArrayList<>(results) : new ArrayList<>();
    }

    public BulkOperationType getOperationType() {
        return operationType;
    }

    public void setOperationType(BulkOperationType operationType) {
        this.operationType = operationType;
    }

    public BulkExecutionMode getMode() {
        return mode;
    }

    public void setMode(BulkExecutionMode mode) {
        this.mode = mode;
    }

    public boolean isRolledBack() {
        return rolledBack;
    }

    public void setRolledBack(boolean rolledBack) {
        this.rolledBack = rolledBack;
    }

    public int getTotalRequested() {
        return totalRequested;
    }

    public void setTotalRequested(int totalRequested) {
        this.totalRequested = totalRequested;
    }

    public int getSucceededCount() {
        return succeededCount;
    }

    public void setSucceededCount(int succeededCount) {
        this.succeededCount = succeededCount;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public void setFailedCount(int failedCount) {
        this.failedCount = failedCount;
    }

    public int getRolledBackCount() {
        return rolledBackCount;
    }

    public void setRolledBackCount(int rolledBackCount) {
        this.rolledBackCount = rolledBackCount;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }

    public List<BulkTaskItemResult> getResults() {
        return results;
    }

    public void setResults(List<BulkTaskItemResult> results) {
        this.results = results != null ? new ArrayList<>(results) : new ArrayList<>();
    }
}
