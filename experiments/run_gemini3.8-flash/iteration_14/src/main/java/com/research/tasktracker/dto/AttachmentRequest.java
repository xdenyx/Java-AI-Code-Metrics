package com.research.tasktracker.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class AttachmentRequest {

    @NotBlank(message = "Filename is required")
    @Size(max = 255, message = "Filename cannot exceed 255 characters")
    private String filename;

    @NotNull(message = "File size is required")
    @Min(value = 1, message = "File size must be greater than 0 bytes")
    @JsonAlias({"fileSize", "bytes"})
    private Long size;

    @Size(max = 100, message = "MIME type cannot exceed 100 characters")
    @JsonAlias({"contentType", "type"})
    private String mimeType;

    @Size(max = 128, message = "Checksum cannot exceed 128 characters")
    private String checksum;

    public AttachmentRequest() {
    }

    public AttachmentRequest(String filename, Long size) {
        this.filename = filename;
        this.size = size;
        this.mimeType = "application/octet-stream";
    }

    public AttachmentRequest(String filename, Long size, String mimeType, String checksum) {
        this.filename = filename;
        this.size = size;
        this.mimeType = mimeType != null ? mimeType : "application/octet-stream";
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
}
