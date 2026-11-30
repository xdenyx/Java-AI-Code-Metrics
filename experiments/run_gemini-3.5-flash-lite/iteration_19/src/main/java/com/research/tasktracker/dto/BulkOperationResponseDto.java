package com.research.tasktracker.dto;

import java.util.List;

public class BulkOperationResponseDto {

    private int totalProcessed;
    private int successCount;
    private int failureCount;
    private List<BulkItemResultDto> results;

    public BulkOperationResponseDto() {
    }

    public BulkOperationResponseDto(int totalProcessed, int successCount, int failureCount, List<BulkItemResultDto> results) {
        this.totalProcessed = totalProcessed;
        this.successCount = successCount;
        this.failureCount = failureCount;
        this.results = results;
    }

    public int getTotalProcessed() {
        return totalProcessed;
    }

    public void setTotalProcessed(int totalProcessed) {
        this.totalProcessed = totalProcessed;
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

    public List<BulkItemResultDto> getResults() {
        return results;
    }

    public void setResults(List<BulkItemResultDto> results) {
        this.results = results;
    }
}
