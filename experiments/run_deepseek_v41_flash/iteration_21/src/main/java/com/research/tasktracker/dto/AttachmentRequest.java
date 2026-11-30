package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class AttachmentRequest {

    @NotBlank(message = "Filename must not be blank")
    @Size(max = 255, message = "Filename must be at most 255 characters")
    private String filename;

    @Positive(message = "Size must be positive")
    private long sizeBytes;

    @NotBlank(message = "MIME type must not be blank")
    @Size(max = 255, message = "MIME type must be at most 255 characters")
    private String mimeType;

    @NotBlank(message = "Checksum must not be blank")
    @Size(max = 255, message = "Checksum must be at most 255 characters")
    private String checksum;

    public AttachmentRequest() {
    }

    public AttachmentRequest(String filename, long sizeBytes, String mimeType, String checksum) {
        this.filename = filename;
        this.sizeBytes = sizeBytes;
        this.mimeType = mimeType;
        this.checksum = checksum;
    }

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public void setSizeBytes(long sizeBytes) {
        this.sizeBytes = sizeBytes;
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
