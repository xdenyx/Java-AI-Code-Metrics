package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class WebhookRetryProcessResponse {

    private int processedCount;
    private int successCount;
    private int failureCount;
    private List<WebhookDeliveryLogResponse> results = new ArrayList<WebhookDeliveryLogResponse>();

    public WebhookRetryProcessResponse() {
    }

    public WebhookRetryProcessResponse(int processedCount, int successCount, int failureCount, List<WebhookDeliveryLogResponse> results) {
        this.processedCount = processedCount;
        this.successCount = successCount;
        this.failureCount = failureCount;
        if (results != null) {
            this.results = results;
        }
    }

    public int getProcessedCount() {
        return processedCount;
    }

    public void setProcessedCount(int processedCount) {
        this.processedCount = processedCount;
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

    public List<WebhookDeliveryLogResponse> getResults() {
        return results;
    }

    public void setResults(List<WebhookDeliveryLogResponse> results) {
        this.results = results != null ? results : new ArrayList<WebhookDeliveryLogResponse>();
    }
}
