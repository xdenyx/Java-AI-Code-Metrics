package com.research.tasktracker.dto;

public class ProjectStorageQuotaResponse {

    private Long projectId;
    private String projectName;
    private Long usedBytes;
    private Long maxBytes;
    private Long remainingBytes;
    private int fileCount;

    public ProjectStorageQuotaResponse() {
    }

    public ProjectStorageQuotaResponse(Long projectId, String projectName, Long usedBytes, Long maxBytes, Long remainingBytes, int fileCount) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.usedBytes = usedBytes;
        this.maxBytes = maxBytes;
        this.remainingBytes = remainingBytes;
        this.fileCount = fileCount;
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

    public Long getUsedBytes() {
        return usedBytes;
    }

    public void setUsedBytes(Long usedBytes) {
        this.usedBytes = usedBytes;
    }

    public Long getMaxBytes() {
        return maxBytes;
    }

    public void setMaxBytes(Long maxBytes) {
        this.maxBytes = maxBytes;
    }

    public Long getRemainingBytes() {
        return remainingBytes;
    }

    public void setRemainingBytes(Long remainingBytes) {
        this.remainingBytes = remainingBytes;
    }

    public int getFileCount() {
        return fileCount;
    }

    public void setFileCount(int fileCount) {
        this.fileCount = fileCount;
    }
}
