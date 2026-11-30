package com.research.tasktracker.dto;

public class ProjectStorageSummaryResponse {

    private Long projectId;
    private String projectName;
    private long totalAttachmentCount;
    private long totalUsedBytes;
    private long maxProjectStorageBytes;
    private long remainingBytes;
    private int maxAttachmentsPerTask;

    public ProjectStorageSummaryResponse() {
    }

    public ProjectStorageSummaryResponse(
            Long projectId,
            String projectName,
            long totalAttachmentCount,
            long totalUsedBytes,
            long maxProjectStorageBytes,
            long remainingBytes,
            int maxAttachmentsPerTask) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.totalAttachmentCount = totalAttachmentCount;
        this.totalUsedBytes = totalUsedBytes;
        this.maxProjectStorageBytes = maxProjectStorageBytes;
        this.remainingBytes = remainingBytes;
        this.maxAttachmentsPerTask = maxAttachmentsPerTask;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public long getTotalAttachmentCount() {
        return totalAttachmentCount;
    }

    public void setTotalAttachmentCount(long totalAttachmentCount) {
        this.totalAttachmentCount = totalAttachmentCount;
    }

    public long getTotalUsedBytes() {
        return totalUsedBytes;
    }

    public void setTotalUsedBytes(long totalUsedBytes) {
        this.totalUsedBytes = totalUsedBytes;
    }

    public long getMaxProjectStorageBytes() {
        return maxProjectStorageBytes;
    }

    public void setMaxProjectStorageBytes(long maxProjectStorageBytes) {
        this.maxProjectStorageBytes = maxProjectStorageBytes;
    }

    public long getRemainingBytes() {
        return remainingBytes;
    }

    public void setRemainingBytes(long remainingBytes) {
        this.remainingBytes = remainingBytes;
    }

    public int getMaxAttachmentsPerTask() {
        return maxAttachmentsPerTask;
    }

    public void setMaxAttachmentsPerTask(int maxAttachmentsPerTask) {
        this.maxAttachmentsPerTask = maxAttachmentsPerTask;
    }
}
