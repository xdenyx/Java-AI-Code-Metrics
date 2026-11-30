package com.research.tasktracker.dto;

public class AttachmentUsageResponse {

    private Long projectId;
    private long usedBytes;
    private long quotaBytes;
    private long remainingBytes;

    public AttachmentUsageResponse() {
    }

    public AttachmentUsageResponse(Long projectId, long usedBytes, long quotaBytes, long remainingBytes) {
        this.projectId = projectId;
        this.usedBytes = usedBytes;
        this.quotaBytes = quotaBytes;
        this.remainingBytes = remainingBytes;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public long getUsedBytes() {
        return usedBytes;
    }

    public void setUsedBytes(long usedBytes) {
        this.usedBytes = usedBytes;
    }

    public long getQuotaBytes() {
        return quotaBytes;
    }

    public void setQuotaBytes(long quotaBytes) {
        this.quotaBytes = quotaBytes;
    }

    public long getRemainingBytes() {
        return remainingBytes;
    }

    public void setRemainingBytes(long remainingBytes) {
        this.remainingBytes = remainingBytes;
    }
}
