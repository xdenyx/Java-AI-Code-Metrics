package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class TaskAttachmentRequest {

    @NotBlank(message = "Filename is required")
    @Size(max = 255, message = "Filename must not exceed 255 characters")
    private String filename;

    @NotNull(message = "File size is required")
    @Positive(message = "File size must be greater than 0")
    private Long size;

    @NotBlank(message = "MIME type is required")
    @Size(max = 150, message = "MIME type must not exceed 150 characters")
    private String mimeType;

    @NotBlank(message = "Checksum is required")
    @Size(max = 128, message = "Checksum must not exceed 128 characters")
    private String checksum;

    public TaskAttachmentRequest() {
    }

    public TaskAttachmentRequest(String filename, Long size, String mimeType, String checksum) {
        this.filename = filename;
        this.size = size;
        this.mimeType = mimeType;
        this.checksum = checksum;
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
}
