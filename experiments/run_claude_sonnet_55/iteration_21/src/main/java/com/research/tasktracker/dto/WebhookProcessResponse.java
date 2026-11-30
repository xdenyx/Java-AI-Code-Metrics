package com.research.tasktracker.dto;

public class WebhookProcessResponse {

    private Long projectId;
    private int processed;
    private int succeeded;
    private int retryScheduled;
    private int exhausted;

    public WebhookProcessResponse() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public int getProcessed() {
        return processed;
    }

    public void setProcessed(int processed) {
        this.processed = processed;
    }

    public int getSucceeded() {
        return succeeded;
    }

    public void setSucceeded(int succeeded) {
        this.succeeded = succeeded;
    }

    public int getRetryScheduled() {
        return retryScheduled;
    }

    public void setRetryScheduled(int retryScheduled) {
        this.retryScheduled = retryScheduled;
    }

    public int getExhausted() {
        return exhausted;
    }

    public void setExhausted(int exhausted) {
        this.exhausted = exhausted;
    }
}
