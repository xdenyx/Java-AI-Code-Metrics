package com.research.tasktracker.dto;

import java.time.LocalDateTime;

public class TaskAttachmentResponse {

    private Long id;
    private Long taskId;
    private Long projectId;
    private String filename;
    private Long size;
    private String mimeType;
    private String checksum;
    private String uploader;
    private String uploaderName;
    private LocalDateTime uploadedAt;

    public TaskAttachmentResponse() {
    }

    public TaskAttachmentResponse(
            Long id,
            Long taskId,
            Long projectId,
            String filename,
            Long size,
            String mimeType,
            String checksum,
            String uploader,
            String uploaderName,
            LocalDateTime uploadedAt) {
        this.id = id;
        this.taskId = taskId;
        this.projectId = projectId;
        this.filename = filename;
        this.size = size;
        this.mimeType = mimeType;
        this.checksum = checksum;
        this.uploader = uploader;
        this.uploaderName = uploaderName;
        this.uploadedAt = uploadedAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public Long getSize() {
        return size;
    }

    public void setSize(Long size) {
        this.size = size;
    }

    public String getMimeType() {
        return mimeType;
    }

    public void setMimeType(String mimeType) {
        this.mimeType = mimeType;
    }

    public String getChecksum() {
        return checksum;
    }

    public void setChecksum(String checksum) {
        this.checksum = checksum;
    }

    public String getUploader() {
        return uploader;
    }

    public void setUploader(String uploader) {
        this.uploader = uploader;
    }

    public String getUploaderName() {
        return uploaderName;
    }

    public void setUploaderName(String uploaderName) {
        this.uploaderName = uploaderName;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(LocalDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }
}
