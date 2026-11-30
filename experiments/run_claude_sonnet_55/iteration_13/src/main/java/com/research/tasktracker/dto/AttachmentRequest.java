package com.research.tasktracker.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class AttachmentRequest {

    @NotBlank(message = "filename must not be blank")
    @Size(max = 255, message = "filename must be at most 255 characters")
    private String filename;

    @NotNull(message = "size must not be null")
    @Min(value = 1, message = "size must be at least 1 byte")
    private Long size;

    @NotBlank(message = "mimeType must not be blank")
    @Pattern(regexp = "^[A-Za-z0-9.+-]+/[A-Za-z0-9.+-]+$", message = "mimeType must look like type/subtype")
    private String mimeType;

    @NotBlank(message = "checksum must not be blank")
    @Pattern(regexp = "^[0-9a-fA-F]{64}$", message = "checksum must be a 64 character hex SHA-256")
    private String checksum;

    public AttachmentRequest() {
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
