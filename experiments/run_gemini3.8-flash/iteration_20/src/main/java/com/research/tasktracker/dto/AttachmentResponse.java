package com.research.tasktracker.dto;

import java.time.LocalDateTime;

public class AttachmentResponse {

    private Long id;
    private Long taskId;
    private String filename;
    private Long size;
    private String mimeType;
    private String checksum;
    private String uploader;
    private String uploaderUsername;
    private String uploaderEmail;
    private LocalDateTime createdAt;

    public AttachmentResponse() {
    }

    public AttachmentResponse(Long id, Long taskId, String filename, Long size, String mimeType, String checksum, String uploader, String uploaderUsername, String uploaderEmail, LocalDateTime createdAt) {
        this.id = id;
        this.taskId = taskId;
        this.filename = filename;
        this.size = size;
        this.mimeType = mimeType;
        this.checksum = checksum;
        this.uploader = uploader;
        this.uploaderUsername = uploaderUsername;
        this.uploaderEmail = uploaderEmail;
        this.createdAt = createdAt;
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

    public Long getFileSize() {
        return size;
    }

    public void setFileSize(Long fileSize) {
        this.size = fileSize;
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
        return uploader != null ? uploader : (uploaderUsername != null ? uploaderUsername : uploaderEmail);
    }

    public void setUploader(String uploader) {
        this.uploader = uploader;
    }

    public String getUploaderUsername() {
        return uploaderUsername;
    }

    public void setUploaderUsername(String uploaderUsername) {
        this.uploaderUsername = uploaderUsername;
    }

    public String getUploaderEmail() {
        return uploaderEmail;
    }

    public void setUploaderEmail(String uploaderEmail) {
        this.uploaderEmail = uploaderEmail;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
